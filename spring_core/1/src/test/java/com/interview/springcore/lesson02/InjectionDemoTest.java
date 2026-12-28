package com.interview.springcore.lesson02;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

// Lesson 2 tests: two beans of one type, and an optional setter dependency.
@ExtendWith(MockitoExtension.class)
class InjectionDemoTest {

    @Mock InjectionDemo.PaymentGateway razorpay;
    @Mock InjectionDemo.PaymentGateway stripe;
    @Mock InjectionDemo.AuditLogger audit;

    InjectionDemo.CheckoutService service;

    @BeforeEach
    void setUp() {
        service = new InjectionDemo.CheckoutService(razorpay, stripe);   // we choose which mock goes where
    }

    @Test
    @DisplayName("Optional absent: no AuditLogger set, checkout still works (no NPE)")
    void worksWithoutAudit() {
        when(razorpay.pay(100)).thenReturn("r100");
        when(stripe.pay(100)).thenReturn("s100");

        assertEquals("r100 | s100 | audit=false", service.checkout(100));
    }

    @Test
    @DisplayName("Optional present: AuditLogger is called with the amount")
    void logsWhenAuditPresent() {
        when(razorpay.pay(100)).thenReturn("r100");
        when(stripe.pay(100)).thenReturn("s100");
        service.setAudit(audit);                                          // setter injection by hand

        assertEquals("r100 | s100 | audit=true", service.checkout(100));
        verify(audit).log("checkout 100");
    }

    @Test
    @DisplayName("Mock throws: default gateway fails, Stripe is never charged")
    void defaultGatewayFails() {
        when(razorpay.pay(100)).thenThrow(new IllegalStateException("razorpay down"));

        assertThrows(IllegalStateException.class, () -> service.checkout(100));   // lambda = Executable.execute(): assertThrows runs it and catches the exception
        verify(stripe, never()).pay(anyInt());
    }

    @Test
    @DisplayName("Wiring: @Primary goes to the plain parameter, @Qualifier(\"stripe\") wins for the other")
    void primaryAndQualifier() {
        try (var ctx = new AnnotationConfigApplicationContext(   // var = AnnotationConfigApplicationContext
                InjectionDemo.RazorpayGateway.class, InjectionDemo.StripeGateway.class,
                InjectionDemo.CheckoutService.class)) {
            assertEquals("razorpay 100 | stripe 100 | audit=false",
                    ctx.getBean(InjectionDemo.CheckoutService.class).checkout(100));
        }
    }
}
