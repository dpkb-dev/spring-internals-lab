package com.interview.springcore.lesson01;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

// Testing gym, Drill 1 (Level 1). Guide: revision/testing-gym.md, section "Drill 1".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=IocDemoPractice
// Answer key: IocDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
@ExtendWith(MockitoExtension.class)
class IocDemoPractice {

    // My ZOMBIES list (write it before the code):
    // O + mood good:
    // E + mood throws:

    // TODO: one @Mock field for the dependency of OrderService

    @Test
    @DisplayName("O / mood good: the client's answer comes back, and the client is charged exactly 500")
    void goodClientAnswerComesBack() {
        // Arrange: stub the mock's charge(500), then build OrderService with it (plain new, no Spring)
        // Act: call placeOrder(500)
        // Assert: the answer came back; charge(500) was called; nothing else was called on the mock
        fail("Write this test");
    }

    @Test
    @DisplayName("E / mood throws: an error from the client reaches the caller")
    void clientErrorReachesCaller() {
        // Arrange: make charge(500) throw an IllegalStateException
        // Act + Assert: placeOrder(500) throws the same exception type
        fail("Write this test");
    }
}
