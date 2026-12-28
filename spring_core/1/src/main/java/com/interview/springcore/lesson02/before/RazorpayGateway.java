package com.interview.springcore.lesson02.before;

// BEFORE (2016 style, Java 8 syntax): id="razorpay" in injection-beans.xml.
public class RazorpayGateway implements PaymentGateway {

    public String pay(int amount) {
        return "razorpay " + amount;
    }
}