package com.interview.springtx.lesson01;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.interview.springtx.lesson01.TransactionBasicsDemo.AppConfig;
import com.interview.springtx.lesson01.TransactionBasicsDemo.InsufficientBalanceException;
import com.interview.springtx.lesson01.TransactionBasicsDemo.TransferService;
import com.interview.springtx.lesson01.TransactionBasicsDemo.WalletLimitException;
import com.interview.springtx.lesson01.TransactionBasicsDemo.WalletNotFoundException;
import com.interview.springtx.lesson01.TransactionBasicsDemo.WalletRepository;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

// Scenario checklist: ZOMBIES (input) + mock moods. After every failure ask the DATABASE, not the return value.
// This class has no @Transactional on purpose: with it, the test's own transaction would hide a missing commit or rollback.
@SpringBootTest(classes = AppConfig.class)
class TransactionBasicsDemoTest {

    @Autowired
    private WalletRepository wallets;

    @Autowired
    private TransferService service;

    @Autowired
    private TransactionTemplate tx;

    @BeforeEach
    void bothWalletsHave1000() {
        wallets.reset();
    }

    private void assertBalances(long asha, long bala) {
        assertEquals(asha, wallets.balance("asha"));
        assertEquals(bala, wallets.balance("bala"));
    }

    // ---------- My rules: write these at work ----------

    @Test
    @DisplayName("O: a good transfer moves the money and is committed")
    void goodTransfer() {
        assertEquals("SUCCESS", service.transfer("asha", "bala", 200));

        assertBalances(800, 1200);
    }

    @Test
    @DisplayName("E: the credit fails, so the debit is rolled back")
    void failedCreditRollsBackTheDebit() {
        // lambda = Executable.execute(): assertThrows runs it and catches the exception
        assertThrows(WalletNotFoundException.class, () -> service.transfer("asha", "ghost", 200));

        assertBalances(1000, 1000);
    }

    @Test
    @DisplayName("B: the whole balance (1000) can be sent")
    void wholeBalanceIsAllowed() {
        service.transfer("asha", "bala", 1000);

        assertBalances(0, 2000);
    }

    @Test
    @DisplayName("B: one rupee more than the balance (1001) is refused, nothing changes")
    void oneMoreThanTheBalanceIsRefused() {
        assertThrows(InsufficientBalanceException.class, () -> service.transfer("asha", "bala", 1001));

        assertBalances(1000, 1000);
    }

    @Test
    @DisplayName("B: receiver ends exactly at the limit (10000): allowed")
    void exactlyAtTheLimit() throws WalletLimitException {
        wallets.credit("bala", 8_800);

        service.transferWithLimitFixed("asha", "bala", 200);

        assertBalances(800, 10_000);
    }

    @Test
    @DisplayName("B + E: receiver would end at 10001: refused, and rollbackFor brings the debit back")
    void overTheLimitRollsBack() {
        wallets.credit("bala", 8_801);

        assertThrows(WalletLimitException.class, () -> service.transferWithLimitFixed("asha", "bala", 200));

        assertBalances(1000, 9_801);
    }

    @Test
    @DisplayName("Template: returns FAILED without an exception, and the debit is rolled back")
    void templateRollsBackWithoutAnException() {
        assertEquals("FAILED", service.transferWithTemplate("asha", "ghost", 200));

        assertBalances(1000, 1000);
    }

    @Test
    @DisplayName("Template: a good transfer is committed")
    void templateCommits() {
        assertEquals("SUCCESS", service.transferWithTemplate("asha", "bala", 200));

        assertBalances(800, 1200);
    }

    // ---------- Spring's behaviour: here to learn it, not needed at work ----------

    @Test
    @DisplayName("Trap A: no @Transactional, the debit stays, 200 is gone")
    void withoutTransactionMoneyIsLost() {
        assertThrows(WalletNotFoundException.class, () -> service.transferNoTx("asha", "ghost", 200));

        assertBalances(800, 1000);
    }

    @Test
    @DisplayName("Trap D: a checked exception COMMITS the debit")
    void checkedExceptionCommits() {
        wallets.credit("bala", 8_900);

        assertThrows(WalletLimitException.class, () -> service.transferWithLimit("asha", "bala", 200));

        assertBalances(800, 9_900);
    }

    @Test
    @DisplayName("Trap F: a swallowed exception COMMITS the debit")
    void swallowedExceptionCommits() {
        assertEquals("FAILED", service.transferSwallowed("asha", "ghost", 200));

        assertBalances(800, 1000);
    }

    @Test
    @DisplayName("The bean is a CGLIB proxy: that object opens and closes the transaction")
    void beanIsAProxy() {
        assertTrue(AopUtils.isCglibProxy(service));
    }

    @Test
    @DisplayName("An object made with new has no proxy, so @Transactional is only a label")
    void newObjectHasNoTransaction() {
        TransferService plain = new TransferService(wallets, tx);

        assertThrows(WalletNotFoundException.class, () -> plain.transfer("asha", "ghost", 200));

        assertBalances(800, 1000);
    }

    @Test
    @DisplayName("Mock mood throws: a mock repository can prove the exception, never the rollback")
    void mockCannotShowARollback() {
        WalletRepository mockWallets = mock(WalletRepository.class);
        doThrow(new WalletNotFoundException("ghost")).when(mockWallets).credit(anyString(), anyLong());
        TransferService plain = new TransferService(mockWallets, tx);

        assertThrows(WalletNotFoundException.class, () -> plain.transfer("asha", "ghost", 200));

        verify(mockWallets).debit("asha", 200);   // the debit was called, and nothing here can tell us if it was undone
    }

    @Test
    @DisplayName("The transaction belongs to the thread: a new thread inside it has none")
    void newThreadHasNoTransaction() {
        AtomicBoolean openInOtherThread = new AtomicBoolean(true);

        tx.executeWithoutResult(status -> {   // lambda = Consumer.accept(status): the template calls it after BEGIN
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            // lambda = Runnable.run(): the new thread runs it
            Thread other = new Thread(() -> openInOtherThread.set(TransactionSynchronizationManager.isActualTransactionActive()));
            other.start();
            try {
                other.join();
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        });

        assertFalse(openInOtherThread.get());
    }
}
