package com.interview.springaop.lesson03;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.interview.springaop.lesson03.ProxyTrapsDemo.AppConfig;
import com.interview.springaop.lesson03.ProxyTrapsDemo.InvoiceService;
import com.interview.springaop.lesson03.ProxyTrapsDemo.LoggedAspect;
import com.interview.springaop.lesson03.ProxyTrapsDemo.OrderService;
import com.interview.springaop.lesson03.ProxyTrapsDemo.SecurityAspect;
import java.util.List;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.core.annotation.Order;

// Testing gym, Drill 12 (Level 3). Guide: revision/testing-gym.md, section "Drill 12".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=ProxyTrapsDemoPractice
// Answer key: ProxyTrapsDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
class ProxyTrapsDemoPractice {

    // My ZOMBIES list (Level 3: you decide the scenarios). One line per test:
    // Z:
    // O:
    // M:
    // B:
    // I:
    // E:
    // Mock moods (good / empty / throws):

    // For every trap write two tests: one that shows the trap, one that shows the fix.

    private AnnotationConfigApplicationContext ctx;
    private OrderService orders;

    @BeforeEach
    void startContainer() {
        ProxyTrapsDemo.LOG.clear();
        ctx = new AnnotationConfigApplicationContext(
                AppConfig.class, InvoiceService.class, OrderService.class, SecurityAspect.class, LoggedAspect.class);
        orders = ctx.getBean(OrderService.class);
    }

    @AfterEach
    void closeContainer() {
        ctx.close();
    }

    @Test
    void deleteMeWhenYouStart() {
        fail("Write your list above, then one @Test per line. Delete this method.");
    }
}
