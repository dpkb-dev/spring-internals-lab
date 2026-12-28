package com.interview.springcore.lesson02.before;

// BEFORE (2016 style, Java 8 syntax): id="stripe" in injection-beans.xml.
public class StripeGateway implements PaymentGateway {

    public String pay(int amount) {
        return "stripe " + amount;
    }
}