package com.interview.springaop.lesson01;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.After;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

// Lesson 1: AOP basics. PaymentService holds only business logic.
// Logging and audit are added from outside: Spring puts a proxy in front of the bean, and the proxy runs the advice.
public class AopBasicsDemo {

    static final List<String> LOG = new ArrayList<>();   // demo only: records the order of calls for the test

    static void log(String line) {
        LOG.add(line);
        System.out.println(line);
    }

    // ===== Custom annotation: marks the methods the audit team wants to track =====
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)   // RUNTIME, or Spring cannot see the annotation while the app runs
    @interface Audited {
    }

    // ===== Target: only business logic. No logging, no audit code inside =====
    @Service
    static class PaymentService {

        public String pay(String orderId, int amount) {
            if (amount <= 0) {
                throw new IllegalArgumentException("amount must be > 0");
            }
            log("      PaymentService.pay: charged " + amount + " for " + orderId);
            return "receipt-" + orderId;
        }

        @Audited
        public void refund(String orderId) {
            log("      PaymentService.refund: refunded " + orderId);
        }
    }

    // ===== Aspect 1: all 5 advice types on one pointcut =====
    @Aspect
    @Component
    static class LoggingAspect {

        // Pointcut = WHERE to apply. Here: the pay(..) method of PaymentService, any arguments.
        @Pointcut("execution(* com.interview.springaop.lesson01.AopBasicsDemo.PaymentService.pay(..))")
        void payMethod() {
        }

        @Around("payMethod()")
        Object around(ProceedingJoinPoint pjp) throws Throwable {
            log("  @Around start: " + pjp.getSignature().getName() + Arrays.toString(pjp.getArgs()));
            try {
                Object result = pjp.proceed();   // run the next advice, and in the end the real method
                log("  @Around end: returned " + result);
                return result;
            } catch (IllegalArgumentException e) {
                log("  @Around end: saw the exception, throw it again");
                throw e;
            }
        }

        @Before("payMethod()")
        void before(JoinPoint jp) {
            log("    @Before: check args " + Arrays.toString(jp.getArgs()));
        }

        @AfterReturning(pointcut = "payMethod()", returning = "receipt")
        void afterReturning(String receipt) {
            log("    @AfterReturning: save " + receipt);
        }

        @AfterThrowing(pointcut = "payMethod()", throwing = "ex")
        void afterThrowing(IllegalArgumentException ex) {
            log("    @AfterThrowing: alert, " + ex.getMessage());
        }

        @After("payMethod()")
        void after() {
            log("    @After: always runs, like finally");
        }
    }

    // ===== Aspect 2: real-project style. Runs on any method marked @Audited =====
    @Aspect
    @Component
    static class AuditAspect {

        // The annotation type comes from the parameter "audited", so the pointcut needs no class name.
        @Before("@annotation(audited)")
        void audit(JoinPoint jp, Audited audited) {
            log("  AUDIT: " + jp.getSignature().getName() + " called with " + Arrays.toString(jp.getArgs()));
        }
    }

    // ===== Switches AOP on. In Spring Boot you skip this: AopAutoConfiguration does it =====
    @Configuration
    @EnableAspectJAutoProxy
    static class AppConfig {
    }

    public static void main(String[] args) {
        try (var ctx = new AnnotationConfigApplicationContext(   // var = AnnotationConfigApplicationContext
                AppConfig.class, PaymentService.class, LoggingAspect.class, AuditAspect.class)) {

            PaymentService payments = ctx.getBean(PaymentService.class);
            log("A bean class: " + payments.getClass().getSimpleName());

            log("B pay(A1, 500)");
            String receipt = payments.pay("A1", 500);
            log("B main got: " + receipt);

            log("C pay(A2, 0)");
            try {
                payments.pay("A2", 0);
            } catch (IllegalArgumentException e) {
                log("C main caught: " + e.getMessage());
            }

            log("D refund(A1)");
            payments.refund("A1");
        }
    }
}
