package com.interview.springannotations.lesson04;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.springboot3.circuitbreaker.autoconfigure.CircuitBreakerAutoConfiguration;
import java.math.BigDecimal;
import java.util.Deque;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.autoconfigure.cache.CacheAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

// Spring annotations, lesson 4: annotations a bank's payment service uses in production.
// Part A: @Retryable + @Recover (Spring Retry). Part B: @CircuitBreaker (Resilience4j). Part C: @Cacheable / @CacheEvict with expiry (Caffeine).
public class ProductionAnnotationsDemo {

    static class BankTimeoutException extends RuntimeException {
        BankTimeoutException(String message) {
            super(message);
        }
    }

    static class InsufficientFundsException extends RuntimeException {
        InsufficientFundsException(String message) {
            super(message);
        }
    }

    // ===================== Part A: the other bank's API, and a retried transfer =====================
    // The demo and the tests script its answers: "timeout", "funds", or nothing left = success
    static class FakeBankApi {
        final Deque<String> script = new ConcurrentLinkedDeque<>();
        final AtomicInteger calls = new AtomicInteger();

        String transfer(String id) {
            calls.incrementAndGet();
            String next = script.poll();
            if ("timeout".equals(next)) {
                throw new BankTimeoutException("bank did not answer in 2s");
            }
            if ("funds".equals(next)) {
                throw new InsufficientFundsException("balance too low");
            }
            return "OK-" + id;
        }
    }

    @Component
    static class TransferService {
        private final FakeBankApi bank;

        TransferService(FakeBankApi bank) {
            this.bank = bank;
        }

        @Retryable(retryFor = BankTimeoutException.class,             // retry only errors that may pass on the next try
                notRecoverable = InsufficientFundsException.class,     // a business error: no retry, no recover, straight to the caller
                maxAttempts = 3,                                       // 3 attempts in total: the first + 2 retries
                backoff = @Backoff(delay = 50, multiplier = 2))        // wait 50 ms, then 100 ms
        public String transfer(String id) {
            return bank.transfer(id);
        }

        // Runs when every attempt failed. Same return type; the exception first, then the same arguments.
        @Recover
        public String queueForLater(BankTimeoutException e, String id) {
            return "QUEUED-" + id;
        }
    }

    // ===================== Part B + C: the FX rate API (rupees per dollar) =====================
    static class FakeFxApi {
        volatile boolean down;
        final AtomicInteger calls = new AtomicInteger();

        BigDecimal rate(String currency) {
            calls.incrementAndGet();
            if (down) {
                throw new IllegalStateException("FX API down");
            }
            return new BigDecimal("83.10");
        }
    }

    @Component
    static class FxService {
        private final FakeFxApi api;
        private final AtomicInteger fallbacks = new AtomicInteger();

        FxService(FakeFxApi api) {
            this.api = api;
        }

        @CircuitBreaker(name = "fxApi", fallbackMethod = "lastKnownRate")   // settings: resilience4j.circuitbreaker.instances.fxApi.*
        public BigDecimal liveRate(String currency) {
            return api.rate(currency);
        }

        // Fallback: same arguments + the exception. Runs on a failure AND when the circuit is open (the API is not even called).
        public BigDecimal lastKnownRate(String currency, Throwable error) {
            fallbacks.incrementAndGet();
            return new BigDecimal("83.00");
        }

        // A method, not the field: the bean is a proxy, and the proxy's own fields are empty (AOP lesson 3)
        public int fallbacks() {
            return fallbacks.get();
        }
    }

    @Component
    static class RateCache {
        private final FakeFxApi api;

        RateCache(FakeFxApi api) {
            this.api = api;
        }

        @Cacheable("fxRates")      // key = the argument. A hit returns the stored value and the method body does not run
        public BigDecimal cachedRate(String currency) {
            return api.rate(currency);
        }

        @CacheEvict("fxRates")     // removes the entry with the same key, e.g. when treasury publishes a new rate
        public void evict(String currency) {
        }
    }

    @Configuration
    @EnableRetry                   // without it, @Retryable is only a label
    @EnableCaching                 // without it, @Cacheable is only a label
    @ImportAutoConfiguration({AopAutoConfiguration.class, CircuitBreakerAutoConfiguration.class, CacheAutoConfiguration.class})
    @Import({TransferService.class, FxService.class, RateCache.class})
    static class AppConfig {

        @Bean
        FakeBankApi bankApi() {
            return new FakeBankApi();
        }

        @Bean
        FakeFxApi fxApi() {
            return new FakeFxApi();
        }
    }

    static final String[] PROPS = {
        // Circuit breaker "fxApi": judge the last 4 calls; if half or more failed, stay open for 500 ms
        "resilience4j.circuitbreaker.instances.fxApi.sliding-window-size=4",
        "resilience4j.circuitbreaker.instances.fxApi.minimum-number-of-calls=4",
        "resilience4j.circuitbreaker.instances.fxApi.failure-rate-threshold=50",
        "resilience4j.circuitbreaker.instances.fxApi.wait-duration-in-open-state=500ms",
        "resilience4j.circuitbreaker.instances.fxApi.permitted-number-of-calls-in-half-open-state=1",
        // Cache: Caffeine, each entry expires 1 second after it was written (the spec takes d, h, m, s, or ISO like PT0.2S; "200ms" fails)
        "spring.cache.cache-names=fxRates",
        "spring.cache.caffeine.spec=expireAfterWrite=1s"
    };

    static ConfigurableApplicationContext start() {
        return new SpringApplicationBuilder(AppConfig.class)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .logStartupInfo(false)
                .properties("logging.level.root=off")
                .properties(PROPS)
                .run();
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    static void log(String line) {
        System.out.println(line);
    }

    public static void main(String[] args) {
        try (var ctx = start()) {   // var = ConfigurableApplicationContext
            FakeBankApi bank = ctx.getBean(FakeBankApi.class);
            TransferService transfers = ctx.getBean(TransferService.class);

            bank.script.add("timeout");
            bank.script.add("timeout");
            String result = transfers.transfer("T1");
            log("A1 bank times out twice, then OK: " + bank.calls.getAndSet(0) + " attempts -> " + result);

            bank.script.add("timeout");
            bank.script.add("timeout");
            bank.script.add("timeout");
            result = transfers.transfer("T2");
            log("A2 bank always times out: " + bank.calls.getAndSet(0) + " attempts -> recover: " + result);

            bank.script.add("funds");
            try {
                transfers.transfer("T3");
            } catch (InsufficientFundsException e) {
                log("A3 insufficient funds: " + bank.calls.getAndSet(0) + " attempt, no retry -> " + e.getMessage());
            }

            FakeFxApi fx = ctx.getBean(FakeFxApi.class);
            FxService fxService = ctx.getBean(FxService.class);
            var breaker = ctx.getBean(CircuitBreakerRegistry.class).circuitBreaker("fxApi");   // var = io.github.resilience4j.circuitbreaker.CircuitBreaker
            fx.down = true;
            for (int i = 0; i < 8; i++) {
                fxService.liveRate("USD");
            }
            log("B1 FX API down, 8 calls: API called " + fx.calls.getAndSet(0) + " times, fallback "
                    + fxService.fallbacks() + " times, circuit " + breaker.getState());
            fx.down = false;
            sleep(600);
            BigDecimal live = fxService.liveRate("USD");
            log("B2 FX API back, after 500 ms: call -> " + live + ", circuit " + breaker.getState());
            fx.calls.set(0);

            RateCache cache = ctx.getBean(RateCache.class);
            cache.cachedRate("USD");
            cache.cachedRate("USD");
            log("C1 cachedRate(USD) twice: API called " + fx.calls.get() + " time");
            cache.evict("USD");
            cache.cachedRate("USD");
            log("C2 after @CacheEvict(USD), once more: API called " + fx.calls.get() + " times");
            sleep(1100);
            cache.cachedRate("USD");
            log("C3 after the 1 s expiry, once more: API called " + fx.calls.get() + " times");
        }
    }
}
