package com.interview.springannotations.lesson03;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.interview.springannotations.lesson03.AsyncScheduledDemo.AsyncConfig;
import com.interview.springannotations.lesson03.AsyncScheduledDemo.Jobs;
import com.interview.springannotations.lesson03.AsyncScheduledDemo.MdcCopyConfig;
import com.interview.springannotations.lesson03.AsyncScheduledDemo.Notifier;
import com.interview.springannotations.lesson03.AsyncScheduledDemo.ScheduleConfig;
import com.interview.springannotations.lesson03.AsyncScheduledDemo.SharedDb;
import com.interview.springannotations.lesson03.AsyncScheduledDemo.SlowSmsGateway;
import com.interview.springannotations.lesson03.AsyncScheduledDemo.SmsGateway;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

// Testing gym, Drill 13 (Level 3). Guide: revision/testing-gym.md, section "Drill 13".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=AsyncScheduledDemoPractice
// Answer key: AsyncScheduledDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
class AsyncScheduledDemoPractice {

    // My ZOMBIES list (Level 3: you decide the scenarios). One line per test:
    // Z:
    // O:
    // M:
    // B:
    // I:
    // E:
    // Mock moods (good / empty / throws):

    // Do not wait with Thread.sleep: use future.get() or AsyncScheduledDemo.waitUntil(...).

    private final ApplicationContextRunner async = new ApplicationContextRunner().withUserConfiguration(AsyncConfig.class);

    private ApplicationContextRunner asyncWith(SmsGateway gateway) {
        return async.withBean(SmsGateway.class, () -> gateway);   // lambda = Supplier.get(): Spring calls it when it creates this bean
    }

    private static SmsGateway gatewayReturning(String text) {
        SmsGateway gateway = mock(SmsGateway.class);
        when(gateway.send("A1")).thenReturn(text);
        return gateway;
    }

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void deleteMeWhenYouStart() {
        fail("Write your list above, then one @Test per line. Delete this method.");
    }
}
