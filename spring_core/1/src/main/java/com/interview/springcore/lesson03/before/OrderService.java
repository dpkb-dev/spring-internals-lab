package com.interview.springcore.lesson03.before;

// BEFORE (2016 style, Java 8 syntax): constructor cycle, side A. constructor-cycle.xml: <constructor-arg ref="invoiceService"/>.
public class OrderService {

    private final InvoiceService invoice;

    public OrderService(InvoiceService invoice) {
        this.invoice = invoice;
    }
}