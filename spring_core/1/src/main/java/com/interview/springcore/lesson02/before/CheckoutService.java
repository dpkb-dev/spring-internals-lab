package com.interview.springcore.lesson02.before;

// BEFORE (2016 style, Java 8 syntax): mandatory gateways via <constructor-arg>, optional audit via <property> (not written).
public class CheckoutService {

    private final PaymentGateway defaultGateway;
    private final PaymentGateway stripe;
    private AuditLogger audit;

    public CheckoutService(PaymentGateway defaultGateway, PaymentGateway stripe) {
        this.defaultGateway = defaultGateway;
        this.stripe = stripe;
    }

    public void setAudit(AuditLogger audit) {
        this.audit = audit;
    }

    public String checkout(int amount) {
        if (audit != null) {
            audit.log("checkout " + amount);
        }
        return defaultGateway.pay(amount) + " | " + stripe.pay(amount) + " | audit=" + (audit != null);
    }
}