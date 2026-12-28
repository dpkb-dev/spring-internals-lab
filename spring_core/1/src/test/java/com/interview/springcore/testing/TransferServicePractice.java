package com.interview.springcore.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

// Testing gym, Drill 3 (Level 1). Guide: revision/testing-gym.md, section "Drill 3".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=TransferServicePractice
// Answer key: TransferServiceTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
@ExtendWith(MockitoExtension.class)
class TransferServicePractice {

    // Boss drill: no method names this time.
    // 1. Count the decisions in TransferService.transfer(): lines 17, 20, 23, 27, 28, 30, and the 2 saves (37-38).
    // 2. Fill this list, one line per test. Aim for at least 12 tests.
    // Z:
    // O:
    // M:
    // B:
    // I:
    // E:
    // mood empty:
    // mood throws:
    // 3. One @Test per line. Shared setup (mock, service, two accounts) goes in @BeforeEach.

    @Test
    void deleteMeWhenYouStart() {
        fail("Write your list above, then one @Test per line. Delete this method.");
    }
}
