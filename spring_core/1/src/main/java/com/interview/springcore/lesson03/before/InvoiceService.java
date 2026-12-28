package com.interview.springcore.lesson03.before;

// BEFORE (2016 style, Java 8 syntax): constructor cycle, side B. constructor-cycle.xml: <constructor-arg ref="orderService"/>.
public class InvoiceService {

    private final OrderService order;

    public InvoiceService(OrderService order) {
        this.order = order;
    }
}