package com.interview.springcore.lesson04;

import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

// Lesson 4: bean scope. Singleton = one shared object. Prototype = a new object every time you ask.
public class BeanScopeDemo {

    // ===== Singleton (the default): Spring makes ONE object and gives the same one to everybody =====
    @Component
    static class Counter {
        private int count;                         // shared by everyone -> careful

        int next() {
            return ++count;
        }
    }

    // ===== Prototype: Spring makes a NEW object on every getBean / every injection =====
    @Component
    @Scope("prototype")                            // XML (2016): <bean ... scope="prototype"/>
    static class ShoppingCart {
        private final List<String> items = new ArrayList<>();

        void add(String item) {
            items.add(item);
        }

        List<String> items() {
            return items;
        }
    }

    // ===== Trap: prototype injected into a singleton is created only ONCE =====
    @Service
    static class CheckoutWrong {
        private final ShoppingCart cart;           // filled one time, when CheckoutWrong is built

        CheckoutWrong(ShoppingCart cart) {
            this.cart = cart;
        }

        ShoppingCart cart() {
            return cart;                           // same cart for every customer
        }
    }

    // ===== Fix: keep a "cart maker" and ask it for a fresh cart each time =====
    @Service
    static class CheckoutRight {
        private final ObjectProvider<ShoppingCart> carts;

        CheckoutRight(ObjectProvider<ShoppingCart> carts) {
            this.carts = carts;
        }

        ShoppingCart cart() {
            return carts.getObject();              // new cart on every call
        }
    }

    public static void main(String[] args) {
        try (var ctx = new AnnotationConfigApplicationContext(   // var = AnnotationConfigApplicationContext
                Counter.class, ShoppingCart.class, CheckoutWrong.class, CheckoutRight.class)) {

            Counter c1 = ctx.getBean(Counter.class);
            Counter c2 = ctx.getBean(Counter.class);
            System.out.println("1 singleton, same object?     " + (c1 == c2));
            c1.next();
            System.out.println("2 singleton, shared count:    " + c2.next());

            ShoppingCart a = ctx.getBean(ShoppingCart.class);
            ShoppingCart b = ctx.getBean(ShoppingCart.class);
            System.out.println("3 prototype, same object?     " + (a == b));

            CheckoutWrong wrong = ctx.getBean(CheckoutWrong.class);
            System.out.println("4 trap, same cart each time?  " + (wrong.cart() == wrong.cart()));

            CheckoutRight right = ctx.getBean(CheckoutRight.class);
            System.out.println("5 fix, same cart each time?   " + (right.cart() == right.cart()));
        }
    }
}
