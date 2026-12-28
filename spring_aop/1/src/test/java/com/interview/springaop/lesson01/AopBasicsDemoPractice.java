package com.interview.springaop.lesson01;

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

import com.interview.springaop.lesson01.AopBasicsDemo.AppConfig;
import com.interview.springaop.lesson01.AopBasicsDemo.AuditAspect;
import com.interview.springaop.lesson01.AopBasicsDemo.LoggingAspect;
import com.interview.springaop.lesson01.AopBasicsDemo.PaymentService;
import java.util.List;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

// Testing gym, Drill 10 (Level 3). Guide: revision/testing-gym.md, section "Drill 10".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=AopBasicsDemoPractice
// Answer key: AopBasicsDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
class AopBasicsDemoPractice {

    // My ZOMBIES list (Level 3: you decide the scenarios). One line per test:
    // Z:
    // O:
    // M:
    // B:
    // I:
    // E:
    // Mock moods (good / empty / throws):

    // Part A uses the container below. Part B needs no container: ProceedingJoinPoint and Signature are
    // interfaces, so you can mock them and call new LoggingAspect().around(pjp) yourself.

    private AnnotationConfigApplicationContext ctx;
    private PaymentService payments;

    @BeforeEach
    void startContainer() {
        AopBasicsDemo.LOG.clear();
        ctx = new AnnotationConfigApplicationContext(
                AppConfig.class, PaymentService.class, LoggingAspect.class, AuditAspect.class);
        payments = ctx.getBean(PaymentService.class);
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
