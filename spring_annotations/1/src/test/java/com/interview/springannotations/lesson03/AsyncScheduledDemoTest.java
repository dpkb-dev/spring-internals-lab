package com.interview.springannotations.lesson03;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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

class AsyncScheduledDemoTest {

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

    // ---------- Part A: sync vs async ----------

    @Test
    @DisplayName("Sync: the method runs on the caller's thread")
    void syncRunsOnTheCallerThread() {
        asyncWith(gatewayReturning("ok")).run(ctx -> {   // lambda = ContextConsumer.accept(ctx): run() starts the context, then calls it
            Notifier notifier = ctx.getBean(Notifier.class);
            notifier.sendSync("A1");
            assertThat(notifier.threads()).containsExactly(Thread.currentThread().getName());
        });
    }

    @Test
    @DisplayName("@Async: the method runs on a Boot executor thread (task-...)")
    void asyncRunsOnATaskThread() {
        asyncWith(gatewayReturning("ok")).run(ctx -> {
            Notifier notifier = ctx.getBean(Notifier.class);
            notifier.sendAsync("A1");
            AsyncScheduledDemo.waitUntil(() -> notifier.threads().size() == 1);   // lambda = BooleanSupplier.getAsBoolean(): waitUntil calls it again and again until it is true (max 3 s)
            assertThat(notifier.threads().get(0)).startsWith("task-");
        });
    }

    @Test
    @DisplayName("@Async: the caller gets control back before the 300 ms SMS is done")
    void asyncReturnsBeforeTheWorkEnds() {
        asyncWith(new SlowSmsGateway()).run(ctx -> {
            Notifier notifier = ctx.getBean(Notifier.class);
            long ms = AsyncScheduledDemo.millisOf(() -> notifier.sendAsync("A1"));   // lambda = Runnable.run(): millisOf starts the clock, calls it, stops the clock
            assertThat(ms).isLessThan(250);
        });
    }

    @Test
    @DisplayName("Trap: a self-call skips the proxy, so @Async runs on the caller's thread")
    void selfCallIsNotAsync() {
        asyncWith(gatewayReturning("ok")).run(ctx -> {
            Notifier notifier = ctx.getBean(Notifier.class);
            notifier.sendAsyncViaThis("A1");
            assertThat(notifier.threads()).containsExactly(Thread.currentThread().getName());
        });
    }

    @Configuration
    @Import(Notifier.class)
    static class NoEnableAsyncConfig {
    }

    @Test
    @DisplayName("Trap: without @EnableAsync, @Async is only a label: the call stays sync")
    void noEnableAsyncMeansSync() {
        new ApplicationContextRunner().withUserConfiguration(NoEnableAsyncConfig.class)
                .withBean(SmsGateway.class, () -> gatewayReturning("ok"))
                .run(ctx -> {
                    Notifier notifier = ctx.getBean(Notifier.class);
                    notifier.sendAsync("A1");
                    assertThat(notifier.threads()).containsExactly(Thread.currentThread().getName());
                });
    }

    // ---------- Part B: what comes back (3 mock moods on the gateway) ----------

    @Test
    @DisplayName("Mood 1, good data: the future carries the result to the caller")
    void futureCarriesTheResult() {
        asyncWith(gatewayReturning("SMS-OK for A1")).run(ctx ->
                assertThat(ctx.getBean(Notifier.class).sendWithResult("A1").get()).isEqualTo("SMS-OK for A1"));
    }

    @Test
    @DisplayName("Mood 2, empty data: the future completes with the empty text, no error")
    void futureCarriesAnEmptyResult() {
        asyncWith(gatewayReturning("")).run(ctx ->
                assertThat(ctx.getBean(Notifier.class).sendWithResult("A1").get()).isEmpty());
    }

    @Test
    @DisplayName("Mood 3, gateway throws: the future carries the error to the caller")
    void futureCarriesTheError() {
        SmsGateway down = mock(SmsGateway.class);
        when(down.send("A1")).thenThrow(new IllegalStateException("SMS gateway down"));
        asyncWith(down).run(ctx ->   // next line: lambda = ThrowingCallable.call(): assertThatThrownBy runs it and catches the exception
                assertThatThrownBy(() -> ctx.getBean(Notifier.class).sendWithResult("A1").get())
                        .isInstanceOf(ExecutionException.class)
                        .hasRootCauseMessage("SMS gateway down"));
    }

    @Test
    @DisplayName("Mood 3 on a void method: the caller sees nothing, the AsyncUncaughtExceptionHandler gets the error")
    void voidErrorGoesToTheHandler() {
        SmsGateway down = mock(SmsGateway.class);
        when(down.send("A1")).thenThrow(new IllegalStateException("SMS gateway down"));
        asyncWith(down).run(ctx -> {
            AsyncConfig config = ctx.getBean(AsyncConfig.class);
            ctx.getBean(Notifier.class).sendAsync("A1");
            AsyncScheduledDemo.waitUntil(() -> !config.handler.errors.isEmpty());
            assertThat(config.handler.errors).containsExactly("sendAsync: SMS gateway down");
        });
    }

    // ---------- Part C: MDC traceId ----------

    @Test
    @DisplayName("No TaskDecorator: the worker thread has no traceId")
    void traceIdLostWithoutDecorator() {
        asyncWith(gatewayReturning("ok")).run(ctx -> {
            MDC.put("traceId", "T-101");
            assertThat(ctx.getBean(Notifier.class).traceIdOnWorker().get()).isNull();
        });
    }

    @Test
    @DisplayName("With a TaskDecorator bean, Boot's executor copies the traceId")
    void traceIdCopiedWithDecorator() {
        asyncWith(gatewayReturning("ok")).withUserConfiguration(MdcCopyConfig.class).run(ctx -> {
            MDC.put("traceId", "T-101");
            assertThat(ctx.getBean(Notifier.class).traceIdOnWorker().get()).isEqualTo("T-101");
        });
    }

    // ---------- Boot's defaults (checked, not guessed) ----------

    @Test
    @DisplayName("Boot's executor: 8 core threads, prefix task-, unbounded queue, so max size never matters")
    void bootExecutorDefaults() {
        asyncWith(gatewayReturning("ok")).run(ctx -> {
            ThreadPoolTaskExecutor executor = ctx.getBean("applicationTaskExecutor", ThreadPoolTaskExecutor.class);
            assertThat(executor.getCorePoolSize()).isEqualTo(8);
            assertThat(executor.getThreadNamePrefix()).isEqualTo("task-");
            assertThat(executor.getQueueCapacity()).isEqualTo(Integer.MAX_VALUE);
            assertThat(executor.getMaxPoolSize()).isEqualTo(Integer.MAX_VALUE);
        });
    }

    @Test
    @DisplayName("Boot's scheduler: 1 thread, prefix scheduling-")
    void bootSchedulerDefaults() {
        new ApplicationContextRunner().withUserConfiguration(ScheduleConfig.class).run(ctx -> {
            ThreadPoolTaskScheduler scheduler = ctx.getBean(ThreadPoolTaskScheduler.class);
            assertThat(scheduler.getScheduledThreadPoolExecutor().getCorePoolSize()).isEqualTo(1);
            assertThat(scheduler.getThreadNamePrefix()).isEqualTo("scheduling-");
        });
    }

    // ---------- Part D: @Scheduled pool size ----------

    @Test
    @DisplayName("Pool size 1: both jobs share the single scheduling-1 thread")
    void poolSizeOneUsesOneThread() {
        new ApplicationContextRunner().withUserConfiguration(ScheduleConfig.class).run(ctx -> {
            AsyncScheduledDemo.sleep(400);
            assertThat(ctx.getBean(Jobs.class).threads).containsExactly("scheduling-1");
        });
    }

    @Test
    @DisplayName("Pool size 2: the slow job no longer blocks the fast one")
    void poolSizeTwoUsesTwoThreads() {
        new ApplicationContextRunner().withUserConfiguration(ScheduleConfig.class)
                .withPropertyValues("spring.task.scheduling.pool.size=2")
                .run(ctx -> {
                    AsyncScheduledDemo.sleep(400);
                    assertThat(ctx.getBean(Jobs.class).threads).containsExactlyInAnyOrder("scheduling-1", "scheduling-2");
                });
    }

    // ---------- Part E: 2 pods ----------

    @Test
    @DisplayName("2 pods, no lock: the job runs on both")
    void twoPodsNoLockRunTwice() {
        assertThat(AsyncScheduledDemo.runTwoPods(new SharedDb(false, Duration.ZERO))).isEqualTo(2);
    }

    @Test
    @DisplayName("Trap: lock with lockAtLeastFor 0: pod 1 frees it early, pod 2 runs the same schedule again")
    void lockAtLeastForZeroStillRunsTwice() {
        assertThat(AsyncScheduledDemo.runTwoPods(new SharedDb(true, Duration.ZERO))).isEqualTo(2);
    }

    @Test
    @DisplayName("Lock with lockAtLeastFor 30s: only one pod runs it")
    void lockAtLeastForRunsOnce() {
        assertThat(AsyncScheduledDemo.runTwoPods(new SharedDb(true, Duration.ofSeconds(30)))).isEqualTo(1);
    }

    @Test
    @DisplayName("Lock table: the first taker wins, the second is refused while it is held")
    void secondTakerIsRefused() {
        SharedDb db = new SharedDb(true, Duration.ZERO);
        assertThat(db.tryLock("reconcile", Duration.ofMinutes(5))).isTrue();
        assertThat(db.tryLock("reconcile", Duration.ofMinutes(5))).isFalse();
    }

    @Test
    @DisplayName("Lock table: after lockAtMostFor runs out (pod died), another pod can take it")
    void expiredLockCanBeTaken() {
        SharedDb db = new SharedDb(true, Duration.ZERO);
        assertThat(db.tryLock("reconcile", Duration.ofMillis(1))).isTrue();
        AsyncScheduledDemo.sleep(20);
        assertThat(db.tryLock("reconcile", Duration.ofMinutes(5))).isTrue();
    }
}
