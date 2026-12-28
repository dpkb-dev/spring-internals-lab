package com.interview.springcore.lesson06;

import java.util.ArrayList;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

// Lesson 6: Spring events. The publisher announces "something happened"; listeners react. They never know each other.
public class EventsDemo {

    static final List<String> LOG = new ArrayList<>();   // demo only: records the order of calls for the test

    static void log(String line) {
        LOG.add(line);
        System.out.println(line);
    }

    static String thread() {
        return "[thread=" + Thread.currentThread().getName() + "]";
    }

    // ===== The event: a plain object. record = small immutable data class (Java 16+) =====
    record OrderPlaced(String orderId, int amount) {
    }

    // ===== Publisher: saves the order and announces it. It does not know who listens =====
    @Service
    static class OrderService {
        private final ApplicationEventPublisher publisher;

        OrderService(ApplicationEventPublisher publisher) {
            this.publisher = publisher;
        }

/**
 * Places a new order by publishing an OrderPlaced event
 * @param orderId The unique identifier for the order
 * @param amount The amount/value of the order
 */
        void placeOrder(String orderId, int amount) {
    // Log the order placement start
            log("OrderService: saved " + orderId + " " + thread());
    // Publish the OrderPlaced event to notify other components
            publisher.publishEvent(new OrderPlaced(orderId, amount));
    // Log the completion of order placement
            log("OrderService: done " + orderId);
        }
    }

    // ===== Listener 1: runs for every OrderPlaced =====
    @Component
    static class EmailListener {

        @EventListener
        @Order(1)
        void onOrder(OrderPlaced event) {
            log("EmailListener: mail for " + event.orderId() + " " + thread());
        }
    }

    // ===== Listener 2: runs only when the condition is true =====
    @Component
    static class FraudListener {

        @EventListener(condition = "#event.amount > 10000")
        @Order(2)
        void onBigOrder(OrderPlaced event) {
            log("FraudListener: checking big order " + event.orderId());
        }
    }

    // ===== Listener 3: throws for a bad order, to show that listeners run INSIDE the publisher's call =====
    @Component
    static class InventoryListener {

        @EventListener
        @Order(3)
        void reserve(OrderPlaced event) {
            if (event.amount() <= 0) {
                throw new IllegalArgumentException("amount must be > 0 (order " + event.orderId() + ")");
            }
            log("InventoryListener: reserved " + event.orderId());
        }
    }

    public static void main(String[] args) {
        try (var ctx = new AnnotationConfigApplicationContext(   // var = AnnotationConfigApplicationContext
                OrderService.class, EmailListener.class, FraudListener.class, InventoryListener.class)) {

            OrderService orders = ctx.getBean(OrderService.class);

            orders.placeOrder("A1", 500);
            orders.placeOrder("A2", 50000);

            try {
                orders.placeOrder("A3", 0);
            } catch (IllegalArgumentException e) {
                log("main caught: " + e.getMessage());
            }
        }
    }
}
