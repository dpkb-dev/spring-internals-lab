package com.interview.springcore.lesson01;

import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

// Lesson 1: IoC + constructor injection, runnable with plain spring-context (no Boot needed).
// In Spring Boot 3 the same classes work unchanged; SpringApplication.run(...) creates the container.
public class IocDemo {

    @Component
    static class PaymentClient {
        String charge(int amount) {
            return "charged " + amount;
        }
    }

    @Service
    static class OrderService {
        private final PaymentClient client;

        // Single constructor: Spring injects it, no @Autowired needed.
        OrderService(PaymentClient client) {
            this.client = client;
        }

        String placeOrder(int amount) {
            return client.charge(amount);
        }
    }

    // A hand-written fake, used the way a unit test would use a mock.
    static class FakePaymentClient extends PaymentClient {
        @Override
        String charge(int amount) {
            return "FAKE charged " + amount;
        }
    }

    public static void main(String[] args) {
        // 1. With Spring: the container creates PaymentClient, then calls new OrderService(paymentClient).
        try (var ctx = new AnnotationConfigApplicationContext(PaymentClient.class, OrderService.class)) {   // var = AnnotationConfigApplicationContext
            System.out.println("Spring : " + ctx.getBean(OrderService.class).placeOrder(500));
        }

        // 2. Without Spring (unit test style): constructor injection lets us pass a fake directly.
        var service = new OrderService(new FakePaymentClient());   // var = OrderService
        System.out.println("Test   : " + service.placeOrder(500));
    }
}
