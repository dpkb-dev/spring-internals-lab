package com.interview.springannotations.lesson04;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.fail;

import com.interview.springannotations.lesson04.ProductionAnnotationsDemo.AppConfig;
import com.interview.springannotations.lesson04.ProductionAnnotationsDemo.BankTimeoutException;
import com.interview.springannotations.lesson04.ProductionAnnotationsDemo.FakeBankApi;
import com.interview.springannotations.lesson04.ProductionAnnotationsDemo.FakeFxApi;
import com.interview.springannotations.lesson04.ProductionAnnotationsDemo.FxService;
import com.interview.springannotations.lesson04.ProductionAnnotationsDemo.InsufficientFundsException;
import com.interview.springannotations.lesson04.ProductionAnnotationsDemo.RateCache;
import com.interview.springannotations.lesson04.ProductionAnnotationsDemo.TransferService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.retry.ExhaustedRetryException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

// Testing gym, Drill 14 (Level 3). Guide: revision/testing-gym.md, section "Drill 14".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=ProductionAnnotationsDemoPractice
// Answer key: ProductionAnnotationsDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
class ProductionAnnotationsDemoPractice {

    // My ZOMBIES list (Level 3: you decide the scenarios). One line per test:
    // Z:
    // O:
    // M:
    // B:
    // I:
    // E:
    // Mock moods (good / empty / throws):

    // The fakes count their calls (calls) and follow a script (script.add("timeout")). The count is the proof.

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(AppConfig.class)
            .withPropertyValues(ProductionAnnotationsDemo.PROPS);

    private static CircuitBreaker breaker(org.springframework.context.ApplicationContext ctx) {
        return ctx.getBean(CircuitBreakerRegistry.class).circuitBreaker("fxApi");
    }

    @Test
    void deleteMeWhenYouStart() {
        fail("Write your list above, then one @Test per line. Delete this method.");
    }
}
