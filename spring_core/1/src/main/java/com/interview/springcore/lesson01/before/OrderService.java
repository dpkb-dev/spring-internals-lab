package com.interview.springcore.lesson01.before;

// BEFORE (2016 style, Java 8 syntax): no @Service, no constructor injection.
// ioc-beans.xml uses <property name="client" ref="paymentClient"/>, so Spring calls setClient(...).
public class OrderService {

    private PaymentClient client;

    public void setClient(PaymentClient client) {
        this.client = client;
    }

    public String placeOrder(int amount) {
        return client.charge(amount);
    }
}
