package com.interview.springtx.lesson02;

import java.util.List;
import java.util.concurrent.Callable;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

// Lesson 2: one @Transactional method calls another. Do they share one transaction, or does the inner one get its own?
public class PropagationDemo {

    static void log(String line) {
        System.out.println(line);
    }

    // "...PropagationDemo$TransferService.payAuditJoined" -> "TransferService.payAuditJoined"
    static String txName() {
        String name = TransactionSynchronizationManager.getCurrentTransactionName();
        if (name == null) {
            return "none";
        }
        return name.substring(name.indexOf('$') + 1);
    }

    static class WalletNotFoundException extends RuntimeException {
        WalletNotFoundException(String id) {
            super("no wallet " + id);
        }
    }

    static class CashbackException extends RuntimeException {
        CashbackException(String message) {
            super(message);
        }
    }

    // ===== SQL only =====
    @Repository
    static class BankRepository {
        private final JdbcClient jdbc;

        BankRepository(JdbcClient jdbc) {
            this.jdbc = jdbc;
        }

        void move(String from, String to, long amount) {
            jdbc.sql("UPDATE wallet SET balance = balance - ? WHERE id = ?").params(amount, from).update();
            int rows = jdbc.sql("UPDATE wallet SET balance = balance + ? WHERE id = ?").params(amount, to).update();
            if (rows == 0) {
                throw new WalletNotFoundException(to);
            }
        }

        void insertAudit(String message) {
            jdbc.sql("INSERT INTO audit_log (message) VALUES (?)").param(message).update();
        }

        void insertCashback(String walletId, long amount) {
            jdbc.sql("INSERT INTO cashback (wallet_id, amount) VALUES (?, ?)").params(walletId, amount).update();
        }

        long balance(String id) {
            return jdbc.sql("SELECT balance FROM wallet WHERE id = ?").param(id).query(Long.class).single();
        }

        List<String> audits() {
            return jdbc.sql("SELECT message FROM audit_log ORDER BY id")
                    .query((rs, rowNum) -> rs.getString("message"))   // lambda = RowMapper.mapRow(rs, rowNum): JdbcClient calls it once per row
                    .list();
        }

        long cashbacks() {
            return jdbc.sql("SELECT COUNT(*) FROM cashback").query(Long.class).single();
        }

        // Demo only
        void reset() {
            jdbc.sql("DELETE FROM audit_log").update();
            jdbc.sql("DELETE FROM cashback").update();
            jdbc.sql("DELETE FROM wallet").update();
            jdbc.sql("INSERT INTO wallet (id, balance) VALUES ('asha', 1000), ('bala', 1000)").update();
        }
    }

    // ===== Audit: "who tried what". It must stay even when the transfer fails =====
    @Service
    static class AuditService {
        private final BankRepository bank;

        AuditService(BankRepository bank) {
            this.bank = bank;
        }

        @Transactional   // default = REQUIRED: join the caller's transaction
        public void saveJoined(String message) {
            log("    audit runs in transaction: " + txName());
            bank.insertAudit(message);
        }

        @Transactional(propagation = Propagation.REQUIRES_NEW)   // own transaction, own connection
        public void saveAlone(String message) {
            log("    audit runs in transaction: " + txName());
            bank.insertAudit(message);
        }

        @Transactional(propagation = Propagation.MANDATORY)   // never opens a transaction, only joins one
        public void saveLedgerLine(String message) {
            bank.insertAudit(message);
        }
    }

    // ===== Cashback: nice to have. Its failure must not stop the transfer =====
    @Service
    static class CashbackService {
        private final BankRepository bank;

        CashbackService(BankRepository bank) {
            this.bank = bank;
        }

        @Transactional
        public void giveJoined(String walletId) {
            bank.insertCashback(walletId, 10);
            throw new CashbackException("offer expired");
        }

        @Transactional(propagation = Propagation.NESTED)   // same transaction, but with a savepoint
        public void giveNested(String walletId) {
            bank.insertCashback(walletId, 10);
            throw new CashbackException("offer expired");
        }
    }

    // ===== The outer method: always @Transactional (REQUIRED) =====
    @Service
    static class TransferService {
        private final BankRepository bank;
        private final AuditService audit;
        private final CashbackService cashback;

        TransferService(BankRepository bank, AuditService audit, CashbackService cashback) {
            this.bank = bank;
            this.audit = audit;
            this.cashback = cashback;
        }

        // A. Audit joins, so it is rolled back together with the transfer
        @Transactional
        public String payAuditJoined(String from, String to, long amount) {
            audit.saveJoined(from + " tried " + amount);
            bank.move(from, to, amount);
            return "SUCCESS";
        }

        // B. Audit has its own transaction, so it stays
        @Transactional
        public String payAuditAlone(String from, String to, long amount) {
            audit.saveAlone(from + " tried " + amount);
            bank.move(from, to, amount);
            return "SUCCESS";
        }

        // C. TRAP: we catch the cashback error, but the shared transaction is already marked "rollback only"
        @Transactional
        public String payCashbackJoined(String from, String to, long amount) {
            bank.move(from, to, amount);
            try {
                cashback.giveJoined(from);
            } catch (CashbackException e) {
                log("    caught: " + e.getMessage() + ", going on");
            }
            return "SUCCESS";
        }

        // D. The fix: only the cashback part goes back, to the savepoint
        @Transactional
        public String payCashbackNested(String from, String to, long amount) {
            bank.move(from, to, amount);
            try {
                cashback.giveNested(from);
            } catch (CashbackException e) {
                log("    caught: " + e.getMessage() + ", going on");
            }
            return "SUCCESS";
        }

        // E. TRAP: REQUIRES_NEW on a method of the same class. this.xxx() skips the proxy, so it is ignored
        @Transactional
        public String paySelfCall(String from, String to, long amount) {
            this.saveAuditSelf(from + " tried " + amount);
            bank.move(from, to, amount);
            return "SUCCESS";
        }

        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public void saveAuditSelf(String message) {
            log("    audit runs in transaction: " + txName());
            bank.insertAudit(message);
        }
    }

    @Configuration
    @EnableAutoConfiguration
    @Import({BankRepository.class, AuditService.class, CashbackService.class, TransferService.class})
    static class AppConfig {
    }

    static void show(String title, BankRepository bank, Callable<String> work) {
        bank.reset();
        log(title);
        String outcome;
        try {
            outcome = work.call();
        } catch (Exception e) {
            outcome = e.getClass().getSimpleName();
        }
        log("    " + outcome + ": asha=" + bank.balance("asha") + " bala=" + bank.balance("bala")
                + " audits=" + bank.audits() + " cashbacks=" + bank.cashbacks());
    }

    public static void main(String[] args) {
        try (var ctx = SpringApplication.run(AppConfig.class, args)) {   // var = ConfigurableApplicationContext
            BankRepository bank = ctx.getBean(BankRepository.class);
            TransferService transfers = ctx.getBean(TransferService.class);
            AuditService audit = ctx.getBean(AuditService.class);

            // every () -> below: lambda = Callable.call(): show() runs it after the reset, and catches its exception
            show("A audit REQUIRED, transfer fails", bank, () -> transfers.payAuditJoined("asha", "ghost", 200));
            show("B audit REQUIRES_NEW, transfer fails", bank, () -> transfers.payAuditAlone("asha", "ghost", 200));
            show("C cashback REQUIRED fails, we catch it", bank, () -> transfers.payCashbackJoined("asha", "bala", 200));
            show("D cashback NESTED fails, we catch it", bank, () -> transfers.payCashbackNested("asha", "bala", 200));
            show("E REQUIRES_NEW by self-call, transfer fails", bank, () -> transfers.paySelfCall("asha", "ghost", 200));
            show("F MANDATORY called without a transaction", bank, () -> {
                audit.saveLedgerLine("line 1");
                return "SUCCESS";
            });
        }
    }
}
