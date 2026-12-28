package com.interview.springtx.lesson01;

import java.util.concurrent.Callable;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

// Lesson 1: a wallet to wallet transfer. What @Transactional saves you from, and three ways money still goes missing.
// Core lesson 0 had the same bug: debit saved, credit failed, money gone. Here we fix it.
public class TransactionBasicsDemo {

    static final long WALLET_LIMIT = 10_000;   // the most money one wallet may hold

    static void log(String line) {
        System.out.println(line);
    }

    // ===== Unchecked (RuntimeException): Spring rolls back by default =====
    static class WalletNotFoundException extends RuntimeException {
        WalletNotFoundException(String id) {
            super("no wallet " + id);
        }
    }

    static class InsufficientBalanceException extends RuntimeException {
        InsufficientBalanceException(String id) {
            super("balance too low in " + id);
        }
    }

    // ===== Checked (Exception): Spring COMMITS by default =====
    static class WalletLimitException extends Exception {
        WalletLimitException(String id) {
            super("wallet limit crossed for " + id);
        }
    }

    // ===== SQL only, no business decisions =====
    @Repository
    static class WalletRepository {
        private final JdbcClient jdbc;

        WalletRepository(JdbcClient jdbc) {
            this.jdbc = jdbc;
        }

        void debit(String id, long amount) {
            log("    debit " + id + " (transaction open: " + TransactionSynchronizationManager.isActualTransactionActive() + ")");
            int rows = jdbc.sql("UPDATE wallet SET balance = balance - :amount WHERE id = :id AND balance >= :amount")
                    .param("amount", amount)
                    .param("id", id)
                    .update();
            if (rows == 0) {
                throw new InsufficientBalanceException(id);
            }
        }

        void credit(String id, long amount) {
            int rows = jdbc.sql("UPDATE wallet SET balance = balance + :amount WHERE id = :id")
                    .param("amount", amount)
                    .param("id", id)
                    .update();
            if (rows == 0) {
                throw new WalletNotFoundException(id);
            }
        }

        long balance(String id) {
            return jdbc.sql("SELECT balance FROM wallet WHERE id = :id")
                    .param("id", id)
                    .query(Long.class)
                    .single();
        }

        // Demo only: both wallets back to 1000
        void reset() {
            jdbc.sql("DELETE FROM wallet").update();
            jdbc.sql("INSERT INTO wallet (id, balance) VALUES ('asha', 1000), ('bala', 1000)").update();
        }
    }

    // ===== The business code: every method does debit, then credit =====
    @Service
    static class TransferService {
        private final WalletRepository wallets;
        private final TransactionTemplate tx;   // Boot creates this bean

        TransferService(WalletRepository wallets, TransactionTemplate tx) {
            this.wallets = wallets;
            this.tx = tx;
        }

        // A. No transaction: each UPDATE is saved at once, on its own
        public String transferNoTx(String from, String to, long amount) {
            wallets.debit(from, amount);
            wallets.credit(to, amount);
            return "SUCCESS";
        }

        // B, C. One transaction: both UPDATEs are saved, or none
        @Transactional
        public String transfer(String from, String to, long amount) {
            wallets.debit(from, amount);
            wallets.credit(to, amount);
            return "SUCCESS";
        }

        // D. TRAP: a checked exception does not roll back, so the debit is saved
        @Transactional
        public String transferWithLimit(String from, String to, long amount) throws WalletLimitException {
            wallets.debit(from, amount);
            checkLimit(to, amount);
            wallets.credit(to, amount);
            return "SUCCESS";
        }

        // E. The fix for D
        @Transactional(rollbackFor = WalletLimitException.class)
        public String transferWithLimitFixed(String from, String to, long amount) throws WalletLimitException {
            wallets.debit(from, amount);
            checkLimit(to, amount);
            wallets.credit(to, amount);
            return "SUCCESS";
        }

        // F. TRAP: the exception is caught here, so Spring never sees it and commits the debit
        @Transactional
        public String transferSwallowed(String from, String to, long amount) {
            wallets.debit(from, amount);
            try {
                wallets.credit(to, amount);
                return "SUCCESS";
            } catch (WalletNotFoundException e) {
                return "FAILED";
            }
        }

        // G. The same work with TransactionTemplate: we open the transaction by hand and tell Spring to roll back
        public String transferWithTemplate(String from, String to, long amount) {
            return tx.execute(status -> {   // lambda = TransactionCallback.doInTransaction(status): the template calls it after BEGIN, then commits or rolls back
                wallets.debit(from, amount);
                try {
                    wallets.credit(to, amount);
                    return "SUCCESS";
                } catch (WalletNotFoundException e) {
                    status.setRollbackOnly();   // "do not commit this", without throwing anything
                    return "FAILED";
                }
            });
        }

        private void checkLimit(String to, long amount) throws WalletLimitException {
            if (wallets.balance(to) + amount > WALLET_LIMIT) {
                throw new WalletLimitException(to);
            }
        }
    }

    @Configuration
    @EnableAutoConfiguration   // DataSource, JdbcClient, JdbcTransactionManager, TransactionTemplate, @EnableTransactionManagement
    @Import({WalletRepository.class, TransferService.class})
    static class AppConfig {
    }

    // Runs one experiment and prints who has how much money after it
    static void show(String title, WalletRepository wallets, Callable<String> work) {
        wallets.reset();
        log(title);
        String outcome;
        try {
            outcome = work.call();
        } catch (Exception e) {
            outcome = e.getClass().getSimpleName();
        }
        long asha = wallets.balance("asha");
        long bala = wallets.balance("bala");
        log("    " + outcome + ": asha=" + asha + " bala=" + bala + " total=" + (asha + bala));
    }

    public static void main(String[] args) {
        try (var ctx = SpringApplication.run(AppConfig.class, args)) {   // var = ConfigurableApplicationContext
            WalletRepository wallets = ctx.getBean(WalletRepository.class);
            TransferService service = ctx.getBean(TransferService.class);
            log("TransferService bean = " + service.getClass().getSimpleName());

            // every () -> below: lambda = Callable.call(): show() runs it after the reset, and catches its exception
            show("A no transaction, receiver does not exist", wallets, () -> service.transferNoTx("asha", "ghost", 200));
            show("B @Transactional, receiver does not exist", wallets, () -> service.transfer("asha", "ghost", 200));
            show("C @Transactional, all good", wallets, () -> service.transfer("asha", "bala", 200));

            show("D checked exception, limit crossed", wallets, () -> {
                wallets.credit("bala", 8_900);
                return service.transferWithLimit("asha", "bala", 200);
            });
            show("E same as D, with rollbackFor", wallets, () -> {
                wallets.credit("bala", 8_900);
                return service.transferWithLimitFixed("asha", "bala", 200);
            });

            show("F exception caught inside", wallets, () -> service.transferSwallowed("asha", "ghost", 200));
            show("G TransactionTemplate + setRollbackOnly", wallets, () -> service.transferWithTemplate("asha", "ghost", 200));
        }
    }
}
