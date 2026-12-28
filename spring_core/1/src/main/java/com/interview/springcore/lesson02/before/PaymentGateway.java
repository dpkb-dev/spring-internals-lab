package com.interview.springcore.lesson02.before;

// BEFORE (2016 style, Java 8 syntax): two beans implement this, so asking by type is ambiguous.
public interface PaymentGateway {

    String pay(int amount);
}