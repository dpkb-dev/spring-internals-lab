package com.interview.springaop.lesson03;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.List;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.aop.framework.AopContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

// Lesson 3: where Spring AOP proxies break in real apps: self-invocation, final methods, and the order of two aspects.
// The same traps break @Transactional, @Async and @Cacheable, because those are proxies too.
public class ProxyTrapsDemo {

    static final List<String> LOG = new ArrayList<>();   // demo only: records the order of calls for the test

    static void log(String line) {
        LOG.add(line);
        System.out.println(line);
    }

    // ===== Marks the methods we want logged =====
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface Logged {
    }

    // ===== A second bean, used by fix 2 =====
    @Service
    static class InvoiceService {

        @Logged
        public void send(String orderId) {
            log("      InvoiceService.send " + orderId);
        }

        @Override
        public String toString() {
            return "InvoiceService@bean";
        }
    }

    // ===== The target with the traps =====
    @Service
    static class OrderService {
        private final InvoiceService invoices;

        OrderService(InvoiceService invoices) {
            this.invoices = invoices;
        }

        @Logged
        public void placeOrder(String orderId) {
            log("      OrderService.placeOrder " + orderId);
            this.sendInvoice(orderId);   // TRAP: a call on "this" never goes through the proxy
        }

        @Logged
        public void sendInvoice(String orderId) {
            log("      OrderService.sendInvoice " + orderId);
        }

        // Fix 1: ask Spring for the proxy of the current call (needs exposeProxy = true)
        public void placeOrderViaProxy(String orderId) {
            log("      OrderService.placeOrderViaProxy " + orderId);
            OrderService self = (OrderService) AopContext.currentProxy();
            self.sendInvoice(orderId);
        }

        // Fix 2 (the clean one): the work lives in another bean, so the call goes through that bean's proxy
        public void placeOrderViaOtherBean(String orderId) {
            log("      OrderService.placeOrderViaOtherBean " + orderId);
            invoices.send(orderId);
        }

        // TRAP: a CGLIB subclass cannot override a final method, so it runs on the proxy object itself
        @Logged
        public final String finalMethod() {
            return "invoices field = " + invoices;
        }

        @Logged
        public void refund(String orderId) {
            log("      OrderService.refund " + orderId);
        }
    }

    // ===== Aspect 1: runs first (outer layer), because its @Order number is smaller =====
    @Aspect
    @Component
    @Order(1)
    static class SecurityAspect {

        @Around("execution(* com.interview.springaop.lesson03.ProxyTrapsDemo.OrderService.refund(..))")
        Object check(ProceedingJoinPoint pjp) throws Throwable {
            log("  SECURITY start: " + pjp.getSignature().getName());
            Object result = pjp.proceed();
            log("  SECURITY end: " + pjp.getSignature().getName());
            return result;
        }
    }

    // ===== Aspect 2: logs every @Logged method =====
    @Aspect
    @Component
    @Order(2)
    static class LoggedAspect {

        @Before("@annotation(logged)")
        void logCall(JoinPoint jp, Logged logged) {
            log("    LOG: " + jp.getSignature().getName());
        }
    }

    // ===== exposeProxy = true lets AopContext.currentProxy() work (fix 1) =====
    @Configuration
    @EnableAspectJAutoProxy(exposeProxy = true)
    static class AppConfig {
    }

    public static void main(String[] args) {
        try (var ctx = new AnnotationConfigApplicationContext(   // var = AnnotationConfigApplicationContext
                AppConfig.class, InvoiceService.class, OrderService.class, SecurityAspect.class, LoggedAspect.class)) {

            OrderService orders = ctx.getBean(OrderService.class);

            log("A placeOrder(A1): self-call inside");
            orders.placeOrder("A1");

            log("B sendInvoice(A2): called from outside");
            orders.sendInvoice("A2");

            log("C placeOrderViaProxy(A3): fix 1");
            orders.placeOrderViaProxy("A3");

            log("D placeOrderViaOtherBean(A4): fix 2");
            orders.placeOrderViaOtherBean("A4");

            log("E finalMethod(): " + orders.finalMethod());

            log("F refund(A5): two aspects");
            orders.refund("A5");
        }
    }
}
