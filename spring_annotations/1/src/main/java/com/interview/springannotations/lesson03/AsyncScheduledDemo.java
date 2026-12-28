package com.interview.springannotations.lesson03;

import java.lang.reflect.Method;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import org.slf4j.MDC;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration;
import org.springframework.boot.autoconfigure.task.TaskSchedulingAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// Spring annotations, lesson 3: sync vs @Async, and @Scheduled, in a bank's payment service.
// Part A: sync vs async. Part B: what comes back (CompletableFuture vs void). Part C: the traceId (MDC) on another thread.
// Part D: the @Scheduled thread pool. Part E: one job on 2 pods, and a lock like ShedLock.
public class AsyncScheduledDemo {

    // ===================== Part A + B: sending the payment SMS =====================
    interface SmsGateway {
        String send(String orderId);
    }

    // A real SMS gateway is slow (300 ms here) and sometimes down
    static class SlowSmsGateway implements SmsGateway {
        @Override
        public String send(String orderId) {
            sleep(300);
            if (orderId.startsWith("FAIL")) {
                throw new IllegalStateException("SMS gateway down");
            }
            return "SMS-OK for " + orderId;
        }
    }

    @Component
    static class Notifier {
        private final SmsGateway gateway;
        private final List<String> threads = new CopyOnWriteArrayList<>();   // which thread ran each send

        Notifier(SmsGateway gateway) {
            this.gateway = gateway;
        }

        // Read through a method, not the field: the bean is a proxy, and the proxy's own fields are null (AOP lesson 3)
        public List<String> threads() {
            return threads;
        }

        // No @Async: runs on the caller's thread, so the caller waits 300 ms
        public String sendSync(String orderId) {
            threads.add(Thread.currentThread().getName());
            return gateway.send(orderId);
        }

        // @Async: the proxy hands the call to the task executor and returns at once. Nobody gets the result or the error.
        @Async
        public void sendAsync(String orderId) {
            threads.add(Thread.currentThread().getName());
            gateway.send(orderId);
        }

        // @Async with a future: the caller can wait for the result, or for the error, when it wants
        @Async
        public CompletableFuture<String> sendWithResult(String orderId) {
            threads.add(Thread.currentThread().getName());
            return CompletableFuture.completedFuture(gateway.send(orderId));
        }

        // Reads the logging traceId on the worker thread
        @Async
        public CompletableFuture<String> traceIdOnWorker() {
            return CompletableFuture.completedFuture(MDC.get("traceId"));
        }

        // TRAP: a call on "this" skips the proxy (AOP lesson 3), so sendAsync runs here, on the caller's thread
        public void sendAsyncViaThis(String orderId) {
            this.sendAsync(orderId);
        }
    }

    // Errors from a void @Async method cannot reach the caller. Spring sends them here (the default only logs them).
    static class RecordingHandler implements AsyncUncaughtExceptionHandler {
        final List<String> errors = new CopyOnWriteArrayList<>();

        @Override
        public void handleUncaughtException(Throwable ex, Method method, Object... params) {
            errors.add(method.getName() + ": " + ex.getMessage());
        }
    }

    @Configuration
    @EnableAsync                                                       // without this, @Async is only a label
    @ImportAutoConfiguration(TaskExecutionAutoConfiguration.class)    // Boot's executor "applicationTaskExecutor": threads task-1, task-2 ...
    @Import(Notifier.class)
    static class AsyncConfig implements AsyncConfigurer {
        final RecordingHandler handler = new RecordingHandler();

        @Override
        public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
            return handler;
        }
    }

    @Configuration
    static class RealGatewayConfig {
        @Bean
        SmsGateway smsGateway() {
            return new SlowSmsGateway();
        }
    }

    // ===================== Part C: copy the caller's traceId into the worker thread =====================
    @Configuration
    static class MdcCopyConfig {
        // Boot puts a TaskDecorator bean on its executor. It wraps every task before it is queued.
        @Bean
        TaskDecorator mdcCopier() {
            return task -> {   // lambda = TaskDecorator.decorate(task): the executor calls it for every task
                Map<String, String> callerMdc = MDC.getCopyOfContextMap();   // runs on the caller's thread
                return () -> {   // lambda = Runnable.run(): runs on the worker thread
                    if (callerMdc != null) {
                        MDC.setContextMap(callerMdc);
                    }
                    try {
                        task.run();
                    } finally {
                        MDC.clear();                                           // pool threads are reused: leave no traceId behind
                    }
                };
            };
        }
    }

    // ===================== Part D: two scheduled jobs share Boot's scheduler =====================
    @Component
    static class Jobs {
        final Set<String> threads = ConcurrentHashMap.newKeySet();

        @Scheduled(fixedDelay = 50)          // the next run starts 50 ms after this one ENDS
        public void slowReport() {
            threads.add(Thread.currentThread().getName());
            sleep(150);
        }

        @Scheduled(fixedRate = 10)           // starts every 10 ms, counted from the START of the previous run
        public void fastHeartbeat() {
            threads.add(Thread.currentThread().getName());
        }
    }

    @Configuration
    @EnableScheduling
    @ImportAutoConfiguration(TaskSchedulingAutoConfiguration.class)   // Boot's scheduler: pool size 1, thread scheduling-1
    @Import(Jobs.class)
    static class ScheduleConfig {
    }

    // ===================== Part E: the same job on 2 pods =====================
    // The shared database both pods use: a lock table like ShedLock's (lock name -> locked until), and a run counter.
    static class SharedDb {
        final boolean useLock;
        final Duration lockAtLeastFor;
        final AtomicInteger reconcileRuns = new AtomicInteger();
        private final Map<String, Instant> lockedUntil = new ConcurrentHashMap<>();

        SharedDb(boolean useLock, Duration lockAtLeastFor) {
            this.useLock = useLock;
            this.lockAtLeastFor = lockAtLeastFor;
        }

        // Takes the lock only if nobody holds it now. lockAtMostFor = safety net if the pod dies while holding it.
        boolean tryLock(String name, Duration lockAtMostFor) {
            Instant now = Instant.now();
            Instant mine = now.plus(lockAtMostFor);   // next line: lambda = BiFunction.apply(current, fresh): merge calls it only if this lock name already has a value
            Instant winner = lockedUntil.merge(name, mine, (current, fresh) -> current.isAfter(now) ? current : fresh);
            return winner == mine;   // same object = my value was stored = I got the lock
        }

        // Frees the lock, but not before lockedAt + lockAtLeastFor, so a pod that starts the same run a bit later skips it
        void release(String name, Instant lockedAt) {
            Instant keepUntil = lockedAt.plus(lockAtLeastFor);
            Instant now = Instant.now();
            lockedUntil.put(name, keepUntil.isAfter(now) ? keepUntil : now);
        }
    }

    @Component
    static class ReconcileJob {
        private final SharedDb db;

        ReconcileJob(SharedDb db) {
            this.db = db;
        }

        @Scheduled(fixedRate = 60_000)       // every minute; the first run starts right after the app starts
        public void reconcile() {
            if (!db.useLock) {
                db.reconcileRuns.incrementAndGet();
                return;
            }
            Instant lockedAt = Instant.now();
            if (!db.tryLock("reconcile", Duration.ofMinutes(5))) {
                return;                      // another pod holds the lock: skip this run
            }
            try {
                db.reconcileRuns.incrementAndGet();
            } finally {
                db.release("reconcile", lockedAt);
            }
        }
    }

    @Configuration
    @EnableScheduling
    @ImportAutoConfiguration(TaskSchedulingAutoConfiguration.class)
    @Import(ReconcileJob.class)
    static class PodConfig {
    }

    // ===================== helpers =====================
    static ConfigurableApplicationContext start(String[] properties, Class<?>... configs) {
        return new SpringApplicationBuilder(configs)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .logStartupInfo(false)
                .properties("logging.level.root=off")
                .properties(properties)
                .run();
    }

    // One "pod" = one Spring app. Both pods get the same SharedDb object, like two servers on one database.
    static ConfigurableApplicationContext startPod(SharedDb db) {
        return new SpringApplicationBuilder(PodConfig.class)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .logStartupInfo(false)
                .properties("logging.level.root=off")
                .initializers(ctx -> ctx.getBeanFactory().registerSingleton("sharedDb", db))   // lambda = ApplicationContextInitializer.initialize(ctx): called before refresh, so before any bean exists
                .run();
    }

    // Starts pod 1, waits for its first run, then starts pod 2 and gives it time for its first run
    static int runTwoPods(SharedDb db) {
        try (var pod1 = startPod(db)) {   // var = ConfigurableApplicationContext
            waitUntil(() -> db.reconcileRuns.get() >= 1);   // lambda = BooleanSupplier.getAsBoolean(): waitUntil calls it again and again until it is true (max 3 s)
            try (var pod2 = startPod(db)) {   // var = ConfigurableApplicationContext
                sleep(300);
            }
        }
        return db.reconcileRuns.get();
    }

    static long millisOf(Runnable call) {
        long start = System.nanoTime();
        call.run();
        return (System.nanoTime() - start) / 1_000_000;
    }

    static void waitUntil(BooleanSupplier done) {
        long end = System.currentTimeMillis() + 3000;
        while (!done.getAsBoolean() && System.currentTimeMillis() < end) {
            sleep(10);
        }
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

    public static void main(String[] args) throws Exception {
        String[] none = {};

        try (var ctx = start(none, AsyncConfig.class, RealGatewayConfig.class)) {   // var = ConfigurableApplicationContext
            Notifier notifier = ctx.getBean(Notifier.class);

            long syncMs = millisOf(() -> notifier.sendSync("A1"));   // lambda = Runnable.run(): millisOf starts the clock, calls it, stops the clock
            boolean onCaller = notifier.threads().get(0).equals(Thread.currentThread().getName());
            log("A1 sync  send: ran on the caller's thread? " + onCaller + ", caller waited? " + (syncMs >= 250));
            long asyncMs = millisOf(() -> notifier.sendAsync("A2"));   // lambda = Runnable.run(): millisOf starts the clock, calls it, stops the clock
            waitUntil(() -> notifier.threads().size() == 2);   // lambda = BooleanSupplier.getAsBoolean(): waitUntil calls it again and again until it is true (max 3 s)
            log("A2 async send: ran on " + notifier.threads().get(1) + ", caller waited? " + (asyncMs >= 250));

            log("B1 future result: " + notifier.sendWithResult("B1").get() + " (ran on " + notifier.threads().get(2) + ")");
            try {
                notifier.sendWithResult("FAIL-B2").get();
            } catch (ExecutionException e) {
                log("B2 future error reached the caller: " + e.getCause().getMessage());
            }
            AsyncConfig config = ctx.getBean(AsyncConfig.class);
            notifier.sendAsync("FAIL-B3");                     // returns at once, no exception here
            waitUntil(() -> !config.handler.errors.isEmpty());   // lambda = BooleanSupplier.getAsBoolean(): waitUntil calls it again and again until it is true (max 3 s)
            log("B3 void method error: caller saw nothing, handler got: " + config.handler.errors.get(0));

            MDC.put("traceId", "T-101");
            log("C1 traceId on worker, no decorator: " + notifier.traceIdOnWorker().get());
            MDC.clear();
        }

        try (var ctx = start(none, AsyncConfig.class, RealGatewayConfig.class, MdcCopyConfig.class)) {   // var = ConfigurableApplicationContext
            MDC.put("traceId", "T-101");
            log("C2 traceId on worker, with TaskDecorator: " + ctx.getBean(Notifier.class).traceIdOnWorker().get());
            MDC.clear();
        }

        for (String poolSize : new String[] {"1", "2"}) {
            try (var ctx = start(new String[] {"spring.task.scheduling.pool.size=" + poolSize}, ScheduleConfig.class)) {   // var = ConfigurableApplicationContext
                sleep(500);
                log("D" + poolSize + " scheduler pool size " + poolSize + ": threads used " + new TreeSet<>(ctx.getBean(Jobs.class).threads));
            }
        }

        log("E1 2 pods, no lock: reconcile ran " + runTwoPods(new SharedDb(false, Duration.ZERO)) + " times");
        log("E2 2 pods, lock, lockAtLeastFor 0s: ran " + runTwoPods(new SharedDb(true, Duration.ZERO)) + " times");
        log("E3 2 pods, lock, lockAtLeastFor 30s: ran " + runTwoPods(new SharedDb(true, Duration.ofSeconds(30))) + " time");
    }
}
