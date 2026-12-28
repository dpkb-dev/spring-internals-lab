package com.interview.springannotations.lesson01;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.interview.springannotations.lesson01.AnnotationGapsDemo.Car;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.Checkout;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.ConsoleNotifier;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.Engine;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.FullConfig;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.Gateway;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.LiteConfig;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.Notifier;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.Razorpay;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.SmsNotifier;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.Stripe;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.NoUniqueBeanDefinitionException;
import org.springframework.beans.factory.UnsatisfiedDependencyException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.stereotype.Component;

class AnnotationGapsDemoTest {

    // ---------- Part A: @Configuration vs @Component ----------

    @Test
    @DisplayName("@Configuration: engine() called inside car() returns the SAME Engine bean")
    void configurationReusesTheBean() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(FullConfig.class)) {
            Engine engineBean = ctx.getBean(Engine.class);
            Car car = ctx.getBean(Car.class);

            assertSame(engineBean, car.engine());
        }
    }

    @Test
    @DisplayName("@Component (lite mode): liteEngine() inside liteCar() makes a NEW Engine")
    void componentMakesANewObject() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(LiteConfig.class)) {
            Engine engineBean = ctx.getBean(Engine.class);
            Car car = ctx.getBean(Car.class);

            assertNotSame(engineBean, car.engine());   // two Engines now: the bean and a hidden one inside Car
        }
    }

    @Test
    @DisplayName("Why: the @Configuration bean is a CGLIB subclass, the @Component bean is the plain class")
    void configurationIsASubclass() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(FullConfig.class, LiteConfig.class)) {
            Class<?> fullClass = ctx.getBean(FullConfig.class).getClass();
            Class<?> liteClass = ctx.getBean(LiteConfig.class).getClass();

            assertTrue(fullClass.getName().contains("$$SpringCGLIB$$"));
            assertEquals(FullConfig.class, fullClass.getSuperclass());
            assertEquals(LiteConfig.class, liteClass);
        }
    }

    // ---------- Part B: @Profile ----------

    @Test
    @DisplayName("@Profile prod: only SmsNotifier is a bean")
    void prodProfilePicksSms() {
        try (AnnotationConfigApplicationContext ctx = AnnotationGapsDemo.withProfile("prod")) {
            Notifier notifier = ctx.getBean(Notifier.class);

            assertInstanceOf(SmsNotifier.class, notifier);
        }
    }

    @Test
    @DisplayName("@Profile dev: only ConsoleNotifier is a bean")
    void devProfilePicksConsole() {
        try (AnnotationConfigApplicationContext ctx = AnnotationGapsDemo.withProfile("dev")) {
            Notifier notifier = ctx.getBean(Notifier.class);

            assertInstanceOf(ConsoleNotifier.class, notifier);
        }
    }

    @Test
    @DisplayName("No active profile: neither bean exists")
    void noProfileNoBean() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(
                ConsoleNotifier.class, SmsNotifier.class)) {
            // lambda = Executable.execute(): assertThrows runs it and catches the exception
            assertThrows(NoSuchBeanDefinitionException.class, () -> ctx.getBean(Notifier.class));
        }
    }

    // ---------- Part C: @Resource vs @Autowired ----------

    @Test
    @DisplayName("@Resource(name) finds stripe by NAME, @Autowired + @Qualifier finds razorpay")
    void resourceByNameAutowiredByType() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(
                Razorpay.class, Stripe.class, Checkout.class)) {

            assertEquals("stripe / razorpay", ctx.getBean(Checkout.class).gateways());
        }
    }

    @Component
    static class NoQualifier {
        @Autowired
        Gateway gateway;                           // 2 Gateways and no @Qualifier: Spring cannot choose
    }

    @Test
    @DisplayName("@Autowired with 2 matches and no @Qualifier fails at startup")
    void autowiredWithTwoMatchesFails() {
        UnsatisfiedDependencyException e = assertThrows(UnsatisfiedDependencyException.class,
                () -> new AnnotationConfigApplicationContext(Razorpay.class, Stripe.class, NoQualifier.class));

        assertInstanceOf(NoUniqueBeanDefinitionException.class, e.getCause());
    }
}
