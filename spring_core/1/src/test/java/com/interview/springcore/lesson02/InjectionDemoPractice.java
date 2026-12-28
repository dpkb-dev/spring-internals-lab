package com.interview.springcore.lesson02;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

// Testing gym, Drill 2 (Level 1). Guide: revision/testing-gym.md, section "Drill 2".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=InjectionDemoPractice
// Answer key: InjectionDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
@ExtendWith(MockitoExtension.class)
class InjectionDemoPractice {

    // My ZOMBIES list:
    // Z:
    // O:
    // E + mood throws:

    // TODO: 3 mocks: two PaymentGateway (razorpay, stripe) and one AuditLogger
    // TODO: a CheckoutService field, built in a @BeforeEach method with the two gateway mocks

    @Test
    @DisplayName("Z / optional absent: no AuditLogger set, checkout still works (no NullPointerException)")
    void worksWithoutAudit() {
        // Arrange: stub both gateways for pay(100)
        // Act: checkout(100)
        // Assert: the full result text, ending with audit=false
        fail("Write this test");
    }

    @Test
    @DisplayName("O / optional present: the AuditLogger gets the amount")
    void logsWhenAuditPresent() {
        // Arrange: stub both gateways, then give the audit mock to the setter
        // Act: checkout(100)
        // Assert: the result ends with audit=true, and audit.log got the exact text
        fail("Write this test");
    }

    @Test
    @DisplayName("E / mood throws: the default gateway fails, so Stripe is never charged")
    void defaultGatewayFails() {
        // Arrange: make razorpay throw. Stub ONLY what the code will call (strict stubs)
        // Act + Assert: checkout(100) throws; then prove stripe.pay was never called
        fail("Write this test");
    }
}
