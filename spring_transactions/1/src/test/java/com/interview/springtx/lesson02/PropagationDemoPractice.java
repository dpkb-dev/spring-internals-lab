package com.interview.springtx.lesson02;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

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

// Testing gym, Drill 16 (Level 2). Guide: revision/testing-gym.md, section "Drill 16".
// Steps: 1) fill the scenario table from the guide in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=PropagationDemoPractice
// Answer key: PropagationDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
@SpringBootTest(classes = AppConfig.class)
class PropagationDemoPractice {

    // My ZOMBIES list. Write one line per test, then ask Step 0 for each: my rule, or Spring's feature?
    // Z:
    // O:
    // M:
    // B:
    // I:
    // E:
    // Mock moods (good / empty / throws):

    // After every call ask three things: asha's balance, bank.audits(), bank.cashbacks()

    @Autowired
    private BankRepository bank;

    @Autowired
    private TransferService transfers;

    @Autowired
    private AuditService audit;

    @BeforeEach
    void cleanTables() {
        bank.reset();
    }

    @Test
    void deleteMeWhenYouStart() {
        fail("Write your list above, then one @Test per line. Delete this method.");
    }
}
