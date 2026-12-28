package com.interview.springcore.lesson01;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

// Lesson 1 tests: a pure unit test (no Spring) and a small wiring test (with Spring).
@ExtendWith(MockitoExtension.class)
class IocDemoTest {

    @Mock
    IocDemo.PaymentClient client;

    @Test
    @DisplayName("Unit: OrderService passes the amount to PaymentClient and returns its answer")
    void placeOrderDelegatesToClient() {
        when(client.charge(500)).thenReturn("ok-500");
        var service = new IocDemo.OrderService(client);     // constructor injection = easy test  (var = IocDemo.OrderService)

        assertEquals("ok-500", service.placeOrder(500));
        verify(client).charge(500);
        verifyNoMoreInteractions(client);
    }

    @Test
    @DisplayName("Unit: an error from PaymentClient reaches the caller")
    void clientFailurePropagates() {
        when(client.charge(500)).thenThrow(new IllegalStateException("gateway down"));
        var service = new IocDemo.OrderService(client);   // var = IocDemo.OrderService

        assertThrows(IllegalStateException.class, () -> service.placeOrder(500));   // lambda = Executable.execute(): assertThrows runs it and catches the exception
    }

    @Test
    @DisplayName("Wiring: Spring injects the real PaymentClient into OrderService")
    void springWiresOrderService() {
        try (var ctx = new AnnotationConfigApplicationContext(   // var = AnnotationConfigApplicationContext
                IocDemo.PaymentClient.class, IocDemo.OrderService.class)) {
            assertEquals("charged 500", ctx.getBean(IocDemo.OrderService.class).placeOrder(500));
        }
    }
}
