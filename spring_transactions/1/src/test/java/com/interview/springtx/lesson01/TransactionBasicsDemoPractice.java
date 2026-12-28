package com.interview.springtx.lesson01;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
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

// Testing gym, Drill 15 (Level 2). Guide: revision/testing-gym.md, section "Drill 15".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=TransactionBasicsDemoPractice
// Answer key: TransactionBasicsDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
@SpringBootTest(classes = AppConfig.class)
class TransactionBasicsDemoPractice {

    // My ZOMBIES list. Write one line per test, then ask Step 0 for each: my rule, or Spring's feature?
    // Z:
    // O:
    // M:
    // B:
    // I:
    // E:
    // Mock moods (good / empty / throws):

    @Autowired
    private WalletRepository wallets;

    @Autowired
    private TransferService service;

    @BeforeEach
    void bothWalletsHave1000() {
        wallets.reset();
    }

    @Test
    @DisplayName("O: a good transfer moves the money")
    void goodTransfer() {
        // asha -> bala 200, then ask the database for both balances
        fail("write me");
    }

    @Test
    @DisplayName("E: the credit fails, the debit is rolled back")
    void failedCreditRollsBackTheDebit() {
        // receiver "ghost": which exception? what must asha still have?
        fail("write me");
    }

    @Test
    @DisplayName("B: the whole balance can be sent")
    void wholeBalanceIsAllowed() {
        // 1000 of 1000
        fail("write me");
    }

    @Test
    @DisplayName("B: one rupee more is refused")
    void oneMoreThanTheBalanceIsRefused() {
        // 1001 of 1000, and nothing changed
        fail("write me");
    }

    @Test
    @DisplayName("B: receiver ends exactly at the wallet limit")
    void exactlyAtTheLimit() {
        // use wallets.credit(...) in Arrange to bring bala close to 10000
        fail("write me");
    }

    @Test
    @DisplayName("B + E: one rupee over the limit is refused and rolled back")
    void overTheLimitRollsBack() {
        // transferWithLimitFixed
        fail("write me");
    }

    @Test
    @DisplayName("Trap: a checked exception commits the debit")
    void checkedExceptionCommits() {
        // transferWithLimit (without rollbackFor)
        fail("write me");
    }

    @Test
    @DisplayName("Trap: a caught exception commits the debit")
    void swallowedExceptionCommits() {
        // transferSwallowed: the return value looks harmless, the database does not
        fail("write me");
    }
}
