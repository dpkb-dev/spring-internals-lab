package com.interview.springtx.lesson02;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.interview.springtx.lesson02.PropagationDemo.AppConfig;
import com.interview.springtx.lesson02.PropagationDemo.AuditService;
import com.interview.springtx.lesson02.PropagationDemo.BankRepository;
import com.interview.springtx.lesson02.PropagationDemo.TransferService;
import com.interview.springtx.lesson02.PropagationDemo.WalletNotFoundException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

// Every test asks the database two things: what stayed, and what went back.
@SpringBootTest(classes = AppConfig.class)
class PropagationDemoTest {

    @Autowired
    private BankRepository bank;

    @Autowired
    private TransferService transfers;

    @Autowired
    private AuditService audit;

    @Autowired
    private PlatformTransactionManager txManager;

    @BeforeEach
    void cleanTables() {
        bank.reset();
    }

    // ---------- My rules: write these at work ----------

    @Test
    @DisplayName("E: transfer fails, but the audit line (REQUIRES_NEW) stays")
    void auditStaysWhenTheTransferFails() {
        // lambda = Executable.execute(): assertThrows runs it and catches the exception
        assertThrows(WalletNotFoundException.class, () -> transfers.payAuditAlone("asha", "ghost", 200));

        assertEquals(1000, bank.balance("asha"));
        assertEquals(List.of("asha tried 200"), bank.audits());
    }

    @Test
    @DisplayName("O: transfer works, audit line is there too")
    void auditAndTransferBothStay() {
        transfers.payAuditAlone("asha", "bala", 200);

        assertEquals(800, bank.balance("asha"));
        assertEquals(List.of("asha tried 200"), bank.audits());
    }

    @Test
    @DisplayName("E: cashback fails (NESTED): the transfer stays, the half-made cashback row does not")
    void cashbackFailureDoesNotStopTheTransfer() {
        assertEquals("SUCCESS", transfers.payCashbackNested("asha", "bala", 200));

        assertEquals(800, bank.balance("asha"));
        assertEquals(1200, bank.balance("bala"));
        assertEquals(0, bank.cashbacks());
    }

    @Test
    @DisplayName("E: a ledger line without a transaction is refused (MANDATORY)")
    void ledgerLineNeedsATransaction() {
        assertThrows(IllegalTransactionStateException.class, () -> audit.saveLedgerLine("line 1"));

        assertEquals(List.of(), bank.audits());
    }

    // ---------- Spring's behaviour: here to learn it ----------

    @Test
    @DisplayName("Trap A: audit with REQUIRED is rolled back together with the transfer")
    void joinedAuditIsLost() {
        assertThrows(WalletNotFoundException.class, () -> transfers.payAuditJoined("asha", "ghost", 200));

        assertEquals(List.of(), bank.audits());
    }

    @Test
    @DisplayName("Trap C: inner REQUIRED fails, outer catches it, commit still fails: UnexpectedRollbackException")
    void catchingDoesNotSaveASharedTransaction() {
        assertThrows(UnexpectedRollbackException.class, () -> transfers.payCashbackJoined("asha", "bala", 200));

        assertEquals(1000, bank.balance("asha"));
        assertEquals(1000, bank.balance("bala"));
    }

    @Test
    @DisplayName("Trap E: REQUIRES_NEW through this.xxx() is ignored, the audit line is lost")
    void selfCallIgnoresRequiresNew() {
        assertThrows(WalletNotFoundException.class, () -> transfers.paySelfCall("asha", "ghost", 200));

        assertEquals(List.of(), bank.audits());
    }

    // Answers: which transaction does the inner method run in? own / outer / none / error
    @ParameterizedTest(name = "{0}: caller has none -> {1}, caller has one -> {2}")
    @DisplayName("All 7 propagation types, with and without a caller transaction")
    @CsvSource({
            "REQUIRED,      own,   outer",
            "REQUIRES_NEW,  own,   own",
            "NESTED,        own,   outer",
            "SUPPORTS,      none,  outer",
            "NOT_SUPPORTED, none,  none",
            "MANDATORY,     error, outer",
            "NEVER,         none,  error"})
    void allSeven(Propagation propagation, String callerHasNone, String callerHasOne) {
        TransactionTemplate inner = new TransactionTemplate(txManager);
        inner.setPropagationBehavior(propagation.value());
        inner.setName("inner");
        TransactionTemplate outer = new TransactionTemplate(txManager);
        outer.setName("outer");

        assertEquals(callerHasNone, whichTransaction(inner));
        // lambda = TransactionCallback.doInTransaction(status): the outer template calls it after BEGIN
        assertEquals(callerHasOne, outer.execute(status -> whichTransaction(inner)));
    }

    private String whichTransaction(TransactionTemplate inner) {
        try {
            return inner.execute(status -> {
                if (!TransactionSynchronizationManager.isActualTransactionActive()) {
                    return "none";
                }
                return "outer".equals(TransactionSynchronizationManager.getCurrentTransactionName()) ? "outer" : "own";
            });
        } catch (IllegalTransactionStateException e) {
            return "error";
        }
    }

    @Test
    @DisplayName("Trap: REQUIRES_NEW needs a second connection; with a pool of 1 it waits, then fails")
    void requiresNewCanEmptyThePool() {
        try (ConfigurableApplicationContext tiny = new SpringApplicationBuilder(AppConfig.class)
                .properties("spring.datasource.hikari.maximum-pool-size=1", "spring.datasource.hikari.connection-timeout=300")
                .run()) {
            tiny.getBean(BankRepository.class).reset();
            TransferService onePool = tiny.getBean(TransferService.class);

            assertThrows(CannotCreateTransactionException.class, () -> onePool.payAuditAlone("asha", "bala", 200));
        }
    }
}
