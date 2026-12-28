package com.interview.springcore.lesson02;

import java.lang.reflect.Field;
import org.springframework.beans.factory.annotation.Autowired;

// Why field injection hurts unit tests, shown without any test framework.
// Same idea as a JUnit test: we want to test ReportService with a fake client, no Spring.
public class FieldInjectionTestProblem {

    interface PaymentClient {
        String charge(int amount);
    }

    static class FakePaymentClient implements PaymentClient {
        public String charge(int amount) { return "FAKE " + amount; }
    }

    // ---- Field injection ----
    static class FieldService {
        @Autowired
        private PaymentClient client;          // only Spring (or reflection) can set this

        String pay(int amount) { return client.charge(amount); }
    }

    // ---- Constructor injection ----
    static class ConstructorService {
        private final PaymentClient client;    // final: must be set, never null

        ConstructorService(PaymentClient client) { this.client = client; }

        String pay(int amount) { return client.charge(amount); }
    }

    public static void main(String[] args) throws Exception {
        // Problem 1: plain `new` compiles, but the dependency is silently null.
        var field = new FieldService();   // var = FieldService
        try {
            field.pay(100);
        } catch (NullPointerException e) {
            System.out.println("1. Field injection, plain new  -> NullPointerException (client is null)");
        }

        // Problem 2: the only way in is reflection. Mockito's @InjectMocks does this internally.
        Field f = FieldService.class.getDeclaredField("client");
        f.setAccessible(true);                 // break encapsulation
        f.set(field, new FakePaymentClient());
        System.out.println("2. Field injection, reflection -> " + field.pay(100) + " (works, but hacky and hidden)");

        // Constructor injection: the compiler forces you to pass the dependency.
        var ctor = new ConstructorService(new FakePaymentClient());   // var = ConstructorService
        System.out.println("3. Constructor injection        -> " + ctor.pay(100) + " (plain Java, no Spring, no reflection)");
        // new ConstructorService();  // does not compile: the missing dependency is caught at compile time
    }
}

