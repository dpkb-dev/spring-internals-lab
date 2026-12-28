package com.interview.springaop.lesson02;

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

import com.interview.springaop.lesson02.ProxyByHandDemo.AuditBeforeAdvice;
import com.interview.springaop.lesson02.ProxyByHandDemo.BigOrderOnly;
import com.interview.springaop.lesson02.ProxyByHandDemo.GetPriceOnly;
import com.interview.springaop.lesson02.ProxyByHandDemo.PriceService;
import com.interview.springaop.lesson02.ProxyByHandDemo.StockService;
import com.interview.springaop.lesson02.ProxyByHandDemo.TimerInterceptor;
import java.lang.reflect.Method;
import java.util.List;
import org.aopalliance.aop.Advice;
import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.aop.support.DefaultPointcutAdvisor;

// Testing gym, Drill 11 (Level 3). Guide: revision/testing-gym.md, section "Drill 11".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=ProxyByHandDemoPractice
// Answer key: ProxyByHandDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
class ProxyByHandDemoPractice {

    // My ZOMBIES list (Level 3: you decide the scenarios). One line per test:
    // Z:
    // O:
    // M:
    // B:
    // I:
    // E:
    // Mock moods (good / empty / throws):

    // Given: the shared LOG is cleared before each test, and proxyWith(...) builds a ProxyFactory proxy
    @BeforeEach
    void clearLog() {
        ProxyByHandDemo.LOG.clear();
    }

    private PriceService proxyWith(Advice... advices) {
        ProxyFactory factory = new ProxyFactory(new StockService());
        for (Advice advice : advices) {
            factory.addAdvice(advice);
        }
        return (PriceService) factory.getProxy();
    }

    @Test
    void deleteMeWhenYouStart() {
        fail("Write your list above, then one @Test per line. Delete this method.");
    }
}
