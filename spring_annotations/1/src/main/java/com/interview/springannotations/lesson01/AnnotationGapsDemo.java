package com.interview.springannotations.lesson01;

import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

// Spring annotations, lesson 1: the gaps left after Spring Core. Part A: @Configuration vs @Component. Part B: @Profile. Part C: @Resource vs @Autowired.
public class AnnotationGapsDemo {

    // ===================== Part A: @Bean inside @Configuration vs inside @Component =====================
    static class Engine {
    }

    static class Car {
        private final Engine engine;

        Car(Engine engine) {
            this.engine = engine;
        }

        Engine engine() {
            return engine;
        }
    }

    // Full mode: Spring makes a CGLIB subclass of this class. It stands in front of every @Bean method.
    @Configuration
    static class FullConfig {

        @Bean
        Engine engine() {
            return new Engine();
        }

        @Bean
        Car car() {
            return new Car(engine());              // looks like a 2nd new Engine, but the subclass returns the bean from the MAP
        }
    }

    // Lite mode: the same code in a @Component. No subclass, so engine() is a plain Java call.
    @Component
    static class LiteConfig {

        @Bean
        Engine liteEngine() {
            return new Engine();
        }

        @Bean
        Car liteCar() {
            return new Car(liteEngine());          // plain call: a brand-new Engine, NOT the bean in the MAP
        }
    }

    // ===================== Part B: @Profile picks beans per environment =====================
    interface Notifier {
        String send(String msg);
    }

    @Component
    @Profile("dev")
    static class ConsoleNotifier implements Notifier {

        public String send(String msg) {
            return "console: " + msg;
        }
    }

    @Component
    @Profile("prod")
    static class SmsNotifier implements Notifier {

        public String send(String msg) {
            return "sms: " + msg;
        }
    }

    // ===================== Part C: @Resource (by NAME) vs @Autowired (by TYPE) =====================
    interface Gateway {
        String name();
    }

    @Component("razorpay")
    static class Razorpay implements Gateway {

        public String name() {
            return "razorpay";
        }
    }

    @Component("stripe")
    static class Stripe implements Gateway {

        public String name() {
            return "stripe";
        }
    }

    @Component
    static class Checkout {

        @Resource(name = "stripe")                 // jakarta (JSR-250): looks up the bean by NAME
        private Gateway main;

        @Autowired                                 // Spring: looks up by TYPE; 2 Gateways, so @Qualifier picks one
        @Qualifier("razorpay")
        private Gateway backup;

        String gateways() {
            return main.name() + " / " + backup.name();
        }
    }

    static AnnotationConfigApplicationContext withProfile(String profile) {
        AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext();
        ctx.getEnvironment().setActiveProfiles(profile);   // Spring Boot: spring.profiles.active=prod
        ctx.register(ConsoleNotifier.class, SmsNotifier.class);
        ctx.refresh();
        return ctx;
    }

    public static void main(String[] args) {
        // Part A
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(FullConfig.class, LiteConfig.class)) {
            Engine engineBean = ctx.getBean("engine", Engine.class);
            Car car = ctx.getBean("car", Car.class);
            System.out.println("A1 @Configuration, car uses the Engine bean?  " + (car.engine() == engineBean));

            Engine liteEngineBean = ctx.getBean("liteEngine", Engine.class);
            Car liteCar = ctx.getBean("liteCar", Car.class);
            System.out.println("A2 @Component, car uses the Engine bean?      " + (liteCar.engine() == liteEngineBean));

            System.out.println("A3 FullConfig class:  " + ctx.getBean(FullConfig.class).getClass().getSimpleName());
            System.out.println("A4 LiteConfig class:  " + ctx.getBean(LiteConfig.class).getClass().getSimpleName());
        }

        // Part B
        try (AnnotationConfigApplicationContext prod = withProfile("prod")) {
            System.out.println("B1 profile prod -> " + prod.getBean(Notifier.class).send("OTP 1234"));
        }
        try (AnnotationConfigApplicationContext dev = withProfile("dev")) {
            System.out.println("B2 profile dev  -> " + dev.getBean(Notifier.class).send("OTP 1234"));
        }

        // Part C
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(
                Razorpay.class, Stripe.class, Checkout.class)) {
            System.out.println("C1 main / backup  -> " + ctx.getBean(Checkout.class).gateways());
        }
    }
}
