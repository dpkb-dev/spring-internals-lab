package com.interview.springcore.lesson06;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.interview.springcore.lesson06.EventsDemo.EmailListener;
import com.interview.springcore.lesson06.EventsDemo.FraudListener;
import com.interview.springcore.lesson06.EventsDemo.InventoryListener;
import com.interview.springcore.lesson06.EventsDemo.OrderPlaced;
import com.interview.springcore.lesson06.EventsDemo.OrderService;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class EventsDemoTest {

    private AnnotationConfigApplicationContext ctx;
    private OrderService orders;

    @BeforeEach
    void startContainer() {
        EventsDemo.LOG.clear();
        ctx = new AnnotationConfigApplicationContext(
                OrderService.class, EmailListener.class, FraudListener.class, InventoryListener.class);
        orders = ctx.getBean(OrderService.class);
    }

    @AfterEach
    void closeContainer() {
        ctx.close();
    }

    @Test
    @DisplayName("Listeners run in @Order, on the SAME thread, before the publisher's next line")
    void listenersRunInOrderOnSameThread() {
        String t = "[thread=" + Thread.currentThread().getName() + "]";

        orders.placeOrder("A1", 500);

        assertEquals(List.of(
                "OrderService: saved A1 " + t,
                "EmailListener: mail for A1 " + t,
                "InventoryListener: reserved A1",
                "OrderService: done A1"),
                EventsDemo.LOG);
    }

    @Test
    @DisplayName("condition: FraudListener skips a small order")
    void conditionSkipsSmallOrder() {
        orders.placeOrder("A1", 500);

        assertFalse(EventsDemo.LOG.contains("FraudListener: checking big order A1"));
    }

    @Test
    @DisplayName("condition: FraudListener runs for a big order")
    void conditionRunsForBigOrder() {
        orders.placeOrder("A2", 50000);

        assertTrue(EventsDemo.LOG.contains("FraudListener: checking big order A2"));
    }

    @Test
    @DisplayName("Sync trap: a listener's exception reaches the publisher, and the publisher stops")
    void listenerExceptionReachesPublisher() {
        assertThrows(IllegalArgumentException.class, () -> orders.placeOrder("A3", 0));   // lambda = Executable.execute(): assertThrows runs it and catches the exception

        assertFalse(EventsDemo.LOG.contains("OrderService: done A3"));
    }

    @Test
    @DisplayName("Loose coupling: with zero listeners the publisher still works")
    void publisherWorksWithoutListeners() {
        try (AnnotationConfigApplicationContext alone = new AnnotationConfigApplicationContext(OrderService.class)) {
            EventsDemo.LOG.clear();

            alone.getBean(OrderService.class).placeOrder("A9", 100);

            assertEquals(2, EventsDemo.LOG.size());        // only "saved" and "done"
        }
    }

    @Test
    @DisplayName("Unit test, no Spring: mock the publisher and verify the event that was sent")
    void unitTestWithMockPublisher() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        OrderService service = new OrderService(publisher);

        service.placeOrder("A1", 500);

        verify(publisher).publishEvent(new OrderPlaced("A1", 500));   // record equals() compares the fields
    }
}



