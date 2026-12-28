package com.interview.springcore.lesson01.before;

// BEFORE (2016 style, Java 8 syntax): no @Component. Spring knows this class only because ioc-beans.xml names it.
public class PaymentClient {

    public String charge(int amount) {
        return "charged " + amount;
    }
}
