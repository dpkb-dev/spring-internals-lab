package com.interview.springcore.lesson04;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.interview.springcore.lesson04.BeanScopeDemo.CheckoutRight;
import com.interview.springcore.lesson04.BeanScopeDemo.CheckoutWrong;
import com.interview.springcore.lesson04.BeanScopeDemo.Counter;
import com.interview.springcore.lesson04.BeanScopeDemo.ShoppingCart;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

// Testing gym, Drill 4 (Level 2). Guide: revision/testing-gym.md, section "Drill 4".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=BeanScopeDemoPractice
// Answer key: BeanScopeDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
class BeanScopeDemoPractice {

    // My ZOMBIES list:
    //

    // TODO: a context field. Start it in @BeforeEach with Counter, ShoppingCart, CheckoutWrong, CheckoutRight.
    // TODO: close it in @AfterEach.

    @Test
    @DisplayName("O / singleton: two getBean calls give the same object")
    void singletonIsSameObject() {
        fail("Write this test");
    }

    @Test
    @DisplayName("M / singleton: the state is shared, so the second next() returns 2")
    void singletonSharesState() {
        fail("Write this test");
    }

    @Test
    @DisplayName("O / prototype: every getBean gives a new object")
    void prototypeIsNewObject() {
        fail("Write this test");
    }

    @Test
    @DisplayName("I / prototype: each object keeps its own state")
    void prototypeHasOwnState() {
        fail("Write this test");
    }

    @Test
    @DisplayName("E / trap: a prototype inside a singleton is injected once, so the cart is always the same")
    void prototypeInsideSingletonIsCreatedOnce() {
        fail("Write this test");
    }

    @Test
    @DisplayName("Fix: ObjectProvider gives a fresh cart on every call")
    void objectProviderGivesFreshCart() {
        fail("Write this test");
    }
}
