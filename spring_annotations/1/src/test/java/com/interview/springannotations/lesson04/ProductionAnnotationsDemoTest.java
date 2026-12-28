package com.interview.springannotations.lesson04;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

class ProductionAnnotationsDemoTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(AppConfig.class)
            .withPropertyValues(ProductionAnnotationsDemo.PROPS);

    // ---------- Part A: @Retryable (3 moods of the bank API: good, times out, business error) ----------

    @Test
    @DisplayName("One: the first try works, so there is no retry")
    void firstTryWorksNoRetry() {
        runner.run(ctx -> {   // lambda = ContextConsumer.accept(ctx): run() starts the context, then calls it
            assertThat(ctx.getBean(TransferService.class).transfer("T1")).isEqualTo("OK-T1");
            assertThat(ctx.getBean(FakeBankApi.class).calls).hasValue(1);
        });
    }

    @Test
    @DisplayName("Two timeouts, then OK: 3 attempts, the caller gets OK")
    void retriesThenSucceeds() {
        runner.run(ctx -> {
            FakeBankApi bank = ctx.getBean(FakeBankApi.class);
            bank.script.add("timeout");
            bank.script.add("timeout");
            assertThat(ctx.getBean(TransferService.class).transfer("T1")).isEqualTo("OK-T1");
            assertThat(bank.calls).hasValue(3);
        });
    }

    @Test
    @DisplayName("Boundary: 3 timeouts use up maxAttempts = 3, then @Recover answers")
    void allAttemptsFailGoesToRecover() {
        runner.run(ctx -> {
            FakeBankApi bank = ctx.getBean(FakeBankApi.class);
            for (int i = 0; i < 3; i++) {
                bank.script.add("timeout");
            }
            assertThat(ctx.getBean(TransferService.class).transfer("T2")).isEqualTo("QUEUED-T2");
            assertThat(bank.calls).hasValue(3);
        });
    }

    @Test
    @DisplayName("Business error: not retried, not recovered, the caller gets it")
    void businessErrorIsNotRetried() {
        runner.run(ctx -> {
            FakeBankApi bank = ctx.getBean(FakeBankApi.class);
            bank.script.add("funds");
            assertThatThrownBy(() -> ctx.getBean(TransferService.class).transfer("T3"))   // lambda = ThrowingCallable.call(): assertThatThrownBy runs it and catches the exception
                    .isInstanceOf(InsufficientFundsException.class);
            assertThat(bank.calls).hasValue(1);
        });
    }

    @Test
    @DisplayName("Backoff: 3 attempts wait 50 ms + 100 ms, so at least 150 ms")
    void backoffWaitsBetweenAttempts() {
        runner.run(ctx -> {
            FakeBankApi bank = ctx.getBean(FakeBankApi.class);
            bank.script.add("timeout");
            bank.script.add("timeout");
            long start = System.nanoTime();
            ctx.getBean(TransferService.class).transfer("T1");
            assertThat((System.nanoTime() - start) / 1_000_000).isGreaterThanOrEqualTo(150);
        });
    }

    @Configuration
    @Import(TransferService.class)
    static class NoEnableRetryConfig {
        @Bean
        FakeBankApi bankApi() {
            return new FakeBankApi();
        }
    }

    @Test
    @DisplayName("Trap: without @EnableRetry, @Retryable is only a label: 1 attempt, the timeout reaches the caller")
    void noEnableRetryNoRetry() {
        new ApplicationContextRunner().withUserConfiguration(NoEnableRetryConfig.class).run(ctx -> {
            FakeBankApi bank = ctx.getBean(FakeBankApi.class);
            bank.script.add("timeout");
            assertThatThrownBy(() -> ctx.getBean(TransferService.class).transfer("T1")).isInstanceOf(BankTimeoutException.class);
            assertThat(bank.calls).hasValue(1);
        });
    }

    // Same as TransferService, but without notRecoverable
    @Component
    static class NoNotRecoverableService {
        private final FakeBankApi bank;

        NoNotRecoverableService(FakeBankApi bank) {
            this.bank = bank;
        }

        @Retryable(retryFor = BankTimeoutException.class, maxAttempts = 3, backoff = @Backoff(delay = 10))
        public String transfer(String id) {
            return bank.transfer(id);
        }

        @Recover
        public String queueForLater(BankTimeoutException e, String id) {
            return "QUEUED-" + id;
        }
    }

    @Configuration
    @EnableRetry
    @Import(NoNotRecoverableService.class)
    static class NoNotRecoverableConfig {
        @Bean
        FakeBankApi bankApi() {
            return new FakeBankApi();
        }
    }

    @Test
    @DisplayName("Trap: without notRecoverable, a business error finds no @Recover for its type: ExhaustedRetryException wraps it")
    void withoutNotRecoverableTheErrorIsWrapped() {
        new ApplicationContextRunner().withUserConfiguration(NoNotRecoverableConfig.class).run(ctx -> {
            FakeBankApi bank = ctx.getBean(FakeBankApi.class);
            bank.script.add("funds");
            assertThatThrownBy(() -> ctx.getBean(NoNotRecoverableService.class).transfer("T3"))
                    .isInstanceOf(ExhaustedRetryException.class)
                    .hasCauseInstanceOf(InsufficientFundsException.class);
            assertThat(bank.calls).hasValue(1);
        });
    }

    // ---------- Part B: @CircuitBreaker ----------

    private static CircuitBreaker breaker(org.springframework.context.ApplicationContext ctx) {
        return ctx.getBean(CircuitBreakerRegistry.class).circuitBreaker("fxApi");
    }

    @Test
    @DisplayName("API up: the circuit stays CLOSED and the real rate comes back")
    void closedCircuitCallsTheApi() {
        runner.run(ctx -> {
            assertThat(ctx.getBean(FxService.class).liveRate("USD")).isEqualByComparingTo("83.10");
            assertThat(breaker(ctx).getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        });
    }

    @Test
    @DisplayName("Boundary: 3 failures are below minimum-number-of-calls = 4, so the circuit stays CLOSED")
    void threeFailuresStayClosed() {
        runner.run(ctx -> {
            ctx.getBean(FakeFxApi.class).down = true;
            for (int i = 0; i < 3; i++) {
                ctx.getBean(FxService.class).liveRate("USD");
            }
            assertThat(breaker(ctx).getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        });
    }

    @Test
    @DisplayName("4 failures open the circuit; calls 5-8 get the fallback without calling the API")
    void openCircuitSkipsTheApi() {
        runner.run(ctx -> {
            FakeFxApi api = ctx.getBean(FakeFxApi.class);
            FxService fx = ctx.getBean(FxService.class);
            api.down = true;
            for (int i = 0; i < 8; i++) {
                assertThat(fx.liveRate("USD")).isEqualByComparingTo("83.00");
            }
            assertThat(api.calls).hasValue(4);
            assertThat(fx.fallbacks()).isEqualTo(8);
            assertThat(breaker(ctx).getState()).isEqualTo(CircuitBreaker.State.OPEN);
        });
    }

    @Test
    @DisplayName("After the open wait, one trial call (HALF_OPEN) succeeds and the circuit CLOSES")
    void halfOpenSuccessCloses() {
        runner.run(ctx -> {
            FakeFxApi api = ctx.getBean(FakeFxApi.class);
            FxService fx = ctx.getBean(FxService.class);
            api.down = true;
            for (int i = 0; i < 4; i++) {
                fx.liveRate("USD");
            }
            api.down = false;
            ProductionAnnotationsDemo.sleep(600);
            assertThat(fx.liveRate("USD")).isEqualByComparingTo("83.10");
            assertThat(breaker(ctx).getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        });
    }

    // ---------- Part C: @Cacheable ----------

    @Test
    @DisplayName("Same key twice: the second call comes from the cache")
    void secondCallFromCache() {
        runner.run(ctx -> {
            RateCache cache = ctx.getBean(RateCache.class);
            cache.cachedRate("USD");
            cache.cachedRate("USD");
            assertThat(ctx.getBean(FakeFxApi.class).calls).hasValue(1);
        });
    }

    @Test
    @DisplayName("Different keys are different entries: USD and EUR call the API once each")
    void differentKeysAreSeparate() {
        runner.run(ctx -> {
            RateCache cache = ctx.getBean(RateCache.class);
            cache.cachedRate("USD");
            cache.cachedRate("EUR");
            assertThat(ctx.getBean(FakeFxApi.class).calls).hasValue(2);
        });
    }

    @Test
    @DisplayName("@CacheEvict removes the entry, so the next call goes to the API")
    void evictForcesReload() {
        runner.run(ctx -> {
            RateCache cache = ctx.getBean(RateCache.class);
            cache.cachedRate("USD");
            cache.evict("USD");
            cache.cachedRate("USD");
            assertThat(ctx.getBean(FakeFxApi.class).calls).hasValue(2);
        });
    }

    @Test
    @DisplayName("Expiry: after expireAfterWrite = 1s the entry is gone")
    void entryExpires() {
        runner.run(ctx -> {
            RateCache cache = ctx.getBean(RateCache.class);
            cache.cachedRate("USD");
            ProductionAnnotationsDemo.sleep(1100);
            cache.cachedRate("USD");
            assertThat(ctx.getBean(FakeFxApi.class).calls).hasValue(2);
        });
    }

    @Test
    @DisplayName("Boot picked Caffeine because it is on the classpath")
    void bootPickedCaffeine() {
        runner.run(ctx -> assertThat(ctx.getBean(org.springframework.cache.CacheManager.class))
                .isInstanceOf(org.springframework.cache.caffeine.CaffeineCacheManager.class));
    }
}
