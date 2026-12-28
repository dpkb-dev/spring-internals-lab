package com.interview.springtx.lesson03;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED;
import static org.springframework.transaction.TransactionDefinition.ISOLATION_READ_UNCOMMITTED;
import static org.springframework.transaction.TransactionDefinition.ISOLATION_REPEATABLE_READ;

import com.interview.springtx.lesson03.IsolationAndLockingDemo.AppConfig;
import com.interview.springtx.lesson03.IsolationAndLockingDemo.CheckoutService;
import com.interview.springtx.lesson03.IsolationAndLockingDemo.IsolationLab;
import com.interview.springtx.lesson03.IsolationAndLockingDemo.ProductRepository;
import com.interview.springtx.lesson03.IsolationAndLockingDemo.SaleService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

// Testing gym, Drill 17 (Level 3). Guide: revision/testing-gym.md, section "Drill 17".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=IsolationAndLockingDemoPractice
// Answer key: IsolationAndLockingDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
@SpringBootTest(classes = AppConfig.class)
class IsolationAndLockingDemoPractice {

    // My ZOMBIES list. Write one line per test, then ask Step 0 for each: my rule, or Spring's feature?
    // Z:
    // O:
    // M:
    // B:
    // I:
    // E:
    // Mock moods (good / empty / throws):

    // Two customers: IsolationAndLockingDemo.race(() -> ..., () -> ...) runs both and gives their answers, sorted.
    // The proof is products.sales(), not the returned text.

    @Autowired
    private ProductRepository products;

    @Autowired
    private SaleService sale;

    @Autowired
    private CheckoutService checkout;

    @BeforeEach
    void onePhoneInStock() {
        products.reset();
    }

    @Test
    void deleteMeWhenYouStart() {
        fail("Write your list above, then one @Test per line. Delete this method.");
    }
}
