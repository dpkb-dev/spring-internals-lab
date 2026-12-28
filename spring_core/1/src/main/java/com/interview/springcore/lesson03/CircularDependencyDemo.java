package com.interview.springcore.lesson03;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

// Lesson 3: circular dependency A -> B -> A, four cases.
// Note: plain Spring Framework allows circular references by default.
//       Spring Boot 2.6+ turns them OFF (spring.main.allow-circular-references=false).
public class CircularDependencyDemo {

    // ---- Case 1 and 4: constructor cycle ----
    @Component
    static class OrderService {
        private final InvoiceService invoice;
        OrderService(InvoiceService invoice) { this.invoice = invoice; }
    }

    @Component
    static class InvoiceService {
        private final OrderService order;
        InvoiceService(OrderService order) { this.order = order; }
    }

    // ---- Case 2 and 3: field cycle ----
    @Component
    static class UserService {
        @Autowired AccountService account;
    }

    @Component
    static class AccountService {
        @Autowired UserService user;
    }

    // ---- Case 4: constructor cycle broken with @Lazy ----
    @Component
    static class CartService {
        private final PriceService price;
        CartService(@Lazy PriceService price) { this.price = price; }   // gets a proxy, real bean later
        String priceClass() { return price.getClass().getSimpleName(); }
    }

    @Component
    static class PriceService {
        private final CartService cart;
        PriceService(CartService cart) { this.cart = cart; }
    }

    static void run(String title, boolean allowCircular, Class<?>... classes) {
        try (var ctx = new AnnotationConfigApplicationContext()) {   // var = AnnotationConfigApplicationContext
            ctx.setAllowCircularReferences(allowCircular);
            ctx.register(classes);
            ctx.refresh();
            System.out.println("OK    " + title);
            if (ctx.containsBean("circularDependencyDemo.CartService")) {
                System.out.println("      CartService holds: " + ctx.getBean(CartService.class).priceClass());
            }
        } catch (Exception e) {
            Throwable root = e;
            while (root.getCause() != null) root = root.getCause();
            System.out.println("FAIL  " + title + " -> " + root.getClass().getSimpleName());
        }
    }

    public static void main(String[] args) {
        run("1. constructor cycle, circular allowed (plain Spring)", true, OrderService.class, InvoiceService.class);
        run("2. field cycle, circular allowed (plain Spring)", true, UserService.class, AccountService.class);
        run("3. field cycle, circular NOT allowed (Spring Boot 2.6+ default)", false, UserService.class, AccountService.class);
        run("4. constructor cycle + @Lazy, circular NOT allowed", false, CartService.class, PriceService.class);
    }
}
