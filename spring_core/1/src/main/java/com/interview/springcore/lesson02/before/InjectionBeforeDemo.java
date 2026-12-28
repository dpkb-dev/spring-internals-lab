package com.interview.springcore.lesson02.before;

import org.springframework.context.support.ClassPathXmlApplicationContext;

// BEFORE (2016 style, Java 8 syntax: no var): every class is in its own file in this package,
// all wiring is in src/main/resources/lesson02/injection-beans.xml.
// Compare with lesson02/StrategyToIocDemo.java (stage 6) and lesson02/InjectionDemo.java (AFTER).
// Note: Spring 6 itself needs Java 17 to run; only the code style here is Java 8.
public class InjectionBeforeDemo {

    public static void main(String[] args) {
        try (ClassPathXmlApplicationContext ctx = new ClassPathXmlApplicationContext("lesson02/injection-beans.xml")) {
            System.out.println("Strategy (ref=pdfProducer in XML): " + ctx.getBean("messageWriter", MessageWriter.class).write("hi"));
            System.out.println("Checkout (constructor-arg refs)  : " + ctx.getBean("checkoutService", CheckoutService.class).checkout(100));

            // By type with two candidates: XML also has no default unless you add primary="true" to one <bean>.
            try {
                ctx.getBean(PaymentGateway.class);
            } catch (Exception e) {
                System.out.println("getBean(PaymentGateway.class)    : " + e.getClass().getSimpleName());
            }
        }
    }
}