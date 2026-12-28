package com.interview.springcore.lesson02;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

// Lesson 2: constructor (mandatory) vs setter (optional) injection, plus two beans of one type.
public class InjectionDemo {

    interface PaymentGateway {
        String pay(int amount);
    }

    @Component
    @Primary                       // default choice when nobody names a bean
    static class RazorpayGateway implements PaymentGateway {
        public String pay(int amount) {
            return "razorpay " + amount; }
    }

    @Component("stripe")
    static class StripeGateway implements PaymentGateway {
        public String pay(int amount) {
            return "stripe " + amount; }
    }

    interface AuditLogger {
        void log(String msg);
    }

    @Service
    static class CheckoutService {
        private final PaymentGateway defaultGateway;   // mandatory -> constructor
        private final PaymentGateway stripe;           // mandatory, picked by name
        private AuditLogger audit;                      // optional -> setter

        CheckoutService(PaymentGateway defaultGateway,
                        @Qualifier("stripe") PaymentGateway stripe) {
            this.defaultGateway = defaultGateway;
            this.stripe = stripe;
        }

        @Autowired(required = false)  // no AuditLogger bean? Spring skips this call
        void setAudit(AuditLogger audit) {
            this.audit = audit;
        }

        String checkout(int amount) {
            if (audit != null) audit.log("checkout " + amount);
            return defaultGateway.pay(amount) + " | " + stripe.pay(amount)
                    + " | audit=" + (audit != null);
        }
    }

    public static void main(String[] args) {
        try (var ctx = new AnnotationConfigApplicationContext(   // var = AnnotationConfigApplicationContext
                RazorpayGateway.class, StripeGateway.class, CheckoutService.class)) {
            System.out.println(ctx.getBean(CheckoutService.class).checkout(100));
        }
    }
}
