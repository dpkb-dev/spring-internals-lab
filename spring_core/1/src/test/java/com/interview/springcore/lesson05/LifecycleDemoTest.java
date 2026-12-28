package com.interview.springcore.lesson05;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.interview.springcore.lesson05.LifecycleDemo.AppConfig;
import com.interview.springcore.lesson05.LifecycleDemo.PaymentClient;
import com.interview.springcore.lesson05.LifecycleDemo.PaymentService;
import com.interview.springcore.lesson05.LifecycleDemo.RecipeEditor;
import com.interview.springcore.lesson05.LifecycleDemo.ReportJob;
import com.interview.springcore.lesson05.LifecycleDemo.WatchPostProcessor;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

// Lifecycle is a container job, so these tests start a small real container. No mocks needed.
class LifecycleDemoTest {

    @BeforeEach
    void clearLog() {
        LifecycleDemo.EVENTS.clear();                 // each test starts with an empty log
    }

    private AnnotationConfigApplicationContext start() {
        return new AnnotationConfigApplicationContext(
                AppConfig.class, PaymentClient.class, RecipeEditor.class, WatchPostProcessor.class, ReportJob.class);
    }

    @Test
    @DisplayName("Startup order: recipes -> constructor -> Aware -> BPP before -> 3 init hooks -> BPP after")
    void startupOrder() {
        try (AnnotationConfigApplicationContext ctx = start()) {
            assertEquals(List.of(
                    "BeanFactoryPostProcessor: recipes ready, paymentService built yet? false",
                    "constructor (dependency injected)",
                    "Aware: my bean name is paymentService",
                    "BeanPostProcessor BEFORE init",
                    "@PostConstruct",
                    "InitializingBean.afterPropertiesSet",
                    "@Bean(initMethod)",
                    "BeanPostProcessor AFTER init (AOP proxies are made here)"),
                    LifecycleDemo.EVENTS);
        }
    }

    @Test
    @DisplayName("BeanFactoryPostProcessor runs before any normal bean object exists")
    void factoryPostProcessorRunsFirst() {
        try (AnnotationConfigApplicationContext ctx = start()) {
            assertEquals("BeanFactoryPostProcessor: recipes ready, paymentService built yet? false",
                    LifecycleDemo.EVENTS.get(0));
        }
    }

    @Test
    @DisplayName("Destroy hooks run only on close, in order: @PreDestroy -> destroy() -> destroyMethod")
    void destroyOrderOnClose() {
        AnnotationConfigApplicationContext ctx = start();
        assertFalse(LifecycleDemo.EVENTS.contains("@PreDestroy"));   // still running: nothing destroyed

        LifecycleDemo.EVENTS.clear();
        ctx.close();

        assertEquals(List.of("@PreDestroy", "DisposableBean.destroy", "@Bean(destroyMethod)"), LifecycleDemo.EVENTS);
    }

    @Test
    @DisplayName("Prototype: @PostConstruct runs on each getBean, @PreDestroy never runs")
    void prototypeIsNeverDestroyed() {
        AnnotationConfigApplicationContext ctx = start();
        ctx.getBean(ReportJob.class);
        ctx.getBean(ReportJob.class);
        ctx.close();
        // lambda = Predicate.test(e): filter calls it once per line and keeps the ones that return true
        long inits = LifecycleDemo.EVENTS.stream().filter(e -> e.equals("ReportJob (prototype) @PostConstruct")).count();
        assertEquals(2, inits);
        assertFalse(LifecycleDemo.EVENTS.contains("ReportJob (prototype) @PreDestroy"));
    }

    @Test
    @DisplayName("Without a container nothing happens: plain new runs only the constructor")
    void plainNewSkipsLifecycle() {
        new PaymentService(new PaymentClient());     // no Spring: no Aware, no @PostConstruct, no destroy

        assertEquals(List.of("constructor (dependency injected)"), LifecycleDemo.EVENTS);
    }
}
