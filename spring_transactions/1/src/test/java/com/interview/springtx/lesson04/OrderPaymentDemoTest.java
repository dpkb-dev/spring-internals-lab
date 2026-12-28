package com.interview.springtx.lesson04;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.interview.springtx.lesson04.OrderPaymentDemo.AppConfig;
import com.interview.springtx.lesson04.OrderPaymentDemo.CheckoutService;
import com.interview.springtx.lesson04.OrderPaymentDemo.MessageBroker;
import com.interview.springtx.lesson04.OrderPaymentDemo.OrderPaid;
import com.interview.springtx.lesson04.OrderPaymentDemo.OrderRepository;
import com.interview.springtx.lesson04.OrderPaymentDemo.OrderService;
import com.interview.springtx.lesson04.OrderPaymentDemo.OutOfStockException;
import com.interview.springtx.lesson04.OrderPaymentDemo.OutboxPublisher;
import com.interview.springtx.lesson04.OrderPaymentDemo.PaymentGateway;
import com.interview.springtx.lesson04.OrderPaymentDemo.PaymentResult;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanInitializationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

// Two levels: the flow with a real database, and CheckoutService alone with mocks (which branch calls what).
@SpringBootTest(classes = AppConfig.class)
class OrderPaymentDemoTest {

    private static final String MAIL = "    mail: order confirmed";

    @Autowired
    private OrderRepository db;

    @Autowired
    private OrderService orders;

    @Autowired
    private CheckoutService checkout;

    @Autowired
    private PaymentGateway gateway;

    @Autowired
    private MessageBroker broker;

    @Autowired
    private OutboxPublisher outbox;

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private TransactionTemplate tx;

    @BeforeEach
    void freshShop() {
        db.reset(5);
        gateway.script.clear();
        gateway.calls = 0;
        broker.down = false;
        broker.received.clear();
        OrderPaymentDemo.LOG.clear();
    }

    // ---------- My rules, real database: write these at work ----------

    @Test
    @DisplayName("O: paid order: status PAID, stock 4, one outbox row, mail sent")
    void normalOrder() {
        assertEquals("PAID", checkout.buy("k1", "phone", 100));

        assertEquals(4, db.stock("phone"));
        assertEquals(1, db.unsentOutbox().size());
        assertTrue(OrderPaymentDemo.LOG.contains(MAIL));
    }

    @Test
    @DisplayName("M: same request key twice: one payment, one stock")
    void doubleClickPaysOnce() {
        checkout.buy("k1", "phone", 100);

        assertEquals("ALREADY PLACED, status PAID", checkout.buy("k1", "phone", 100));

        assertEquals(1, gateway.calls);
        assertEquals(4, db.stock("phone"));
    }

    @Test
    @DisplayName("Z: no stock: no order row, no payment, no mail")
    void outOfStock() {
        db.reset(0);

        // lambda = Executable.execute(): assertThrows runs it and catches the exception
        assertThrows(OutOfStockException.class, () -> checkout.buy("k1", "phone", 100));

        assertThrows(EmptyResultDataAccessException.class, () -> db.status("k1"));
        assertEquals(0, gateway.calls);
        assertFalse(OrderPaymentDemo.LOG.contains(MAIL));
    }

    @Test
    @DisplayName("E: payment declined: FAILED, the stock comes back, no outbox row, no mail")
    void declined() {
        gateway.script.add(PaymentResult.DECLINED);

        assertEquals("FAILED", checkout.buy("k1", "phone", 100));

        assertEquals(5, db.stock("phone"));
        assertEquals(0, db.unsentOutbox().size());
        assertFalse(OrderPaymentDemo.LOG.contains(MAIL));
    }

    @Test
    @DisplayName("E: payment timeout: PENDING, the stock stays reserved")
    void timeoutStaysPending() {
        gateway.script.add(PaymentResult.UNKNOWN);

        assertEquals("PENDING", checkout.buy("k1", "phone", 100));

        assertEquals(4, db.stock("phone"));
    }

    @Test
    @DisplayName("M: markPaid twice (bank callback comes twice): one outbox row")
    void markPaidTwice() {
        long id = orders.reserve("k1", "phone", 100);

        orders.markPaid(id);
        orders.markPaid(id);

        assertEquals(1, db.unsentOutbox().size());
    }

    @Test
    @DisplayName("E: broker down: the row waits; broker up: sent once")
    void outboxTriesAgain() {
        checkout.buy("k1", "phone", 100);

        broker.down = true;
        assertEquals(0, outbox.sendPending());
        assertEquals(1, db.unsentOutbox().size());

        broker.down = false;
        assertEquals(1, outbox.sendPending());
        assertEquals(0, outbox.sendPending());
        assertEquals(1, broker.received.size());
    }

    // ---------- My rules, mocks only: which branch calls what ----------

    private final OrderService mockOrders = mock(OrderService.class);
    private final PaymentGateway mockGateway = mock(PaymentGateway.class);
    private final CheckoutService alone = new CheckoutService(mockOrders, mockGateway);

    @Test
    @DisplayName("Mock mood good (PAID): markPaid, never markFailed")
    void paidBranch() {
        when(mockOrders.reserve("k1", "phone", 100)).thenReturn(7L);
        when(mockGateway.charge("k1", 100)).thenReturn(PaymentResult.PAID);

        alone.buy("k1", "phone", 100);

        verify(mockOrders).markPaid(7);
        verify(mockOrders, never()).markFailed(anyLong());
    }

    @Test
    @DisplayName("Mock mood empty (UNKNOWN): neither markPaid nor markFailed")
    void unknownBranch() {
        when(mockGateway.charge("k1", 100)).thenReturn(PaymentResult.UNKNOWN);

        alone.buy("k1", "phone", 100);

        verify(mockOrders, never()).markPaid(anyLong());
        verify(mockOrders, never()).markFailed(anyLong());
    }

    @Test
    @DisplayName("Mock mood throws (duplicate key): the gateway is not touched")
    void duplicateBranch() {
        when(mockOrders.reserve("k1", "phone", 100)).thenThrow(new DuplicateKeyException("k1"));
        when(mockOrders.status("k1")).thenReturn("PAID");

        assertEquals("ALREADY PLACED, status PAID", alone.buy("k1", "phone", 100));

        verifyNoInteractions(mockGateway);
    }

    // ---------- Spring's behaviour: here to learn it ----------

    @Test
    @DisplayName("The good flow holds 0 connections during the payment call, one big transaction holds 1")
    void connectionsHeldDuringPayment() {
        checkout.buy("k1", "phone", 100);
        checkout.buyInOneBigTransaction("k2", "phone", 100);

        List<String> payments = OrderPaymentDemo.LOG.stream()
                .filter(line -> line.contains("payment call"))   // lambda = Predicate.test(line): filter keeps the lines that say true
                .toList();
        assertTrue(payments.get(0).endsWith("0"));
        assertTrue(payments.get(1).endsWith("1"));
    }

    @Test
    @DisplayName("Trap F: the app dies before the big commit: money taken, no order row")
    void bigTransactionLosesTheOrder() {
        assertThrows(IllegalStateException.class, () ->
                tx.executeWithoutResult(status -> {   // lambda = Consumer.accept(status): the template calls it after BEGIN
                    checkout.buyInOneBigTransaction("k1", "phone", 100);
                    throw new IllegalStateException("server died before commit");
                }));

        assertEquals(1, gateway.calls);
        assertThrows(EmptyResultDataAccessException.class, () -> db.status("k1"));
        assertFalse(OrderPaymentDemo.LOG.contains(MAIL));
    }

    @Test
    @DisplayName("No transaction at all: the AFTER_COMMIT listener never runs")
    void listenerNeedsATransaction() {
        events.publishEvent(new OrderPaid(1));

        assertFalse(OrderPaymentDemo.LOG.contains(MAIL));
    }

    @Component
    static class WrongListener {

        @TransactionalEventListener
        @Transactional   // REQUIRED is not allowed here, use REQUIRES_NEW
        public void save(OrderPaid event) {
        }
    }

    @Test
    @DisplayName("AFTER_COMMIT listener with plain @Transactional: the app does not even start")
    void listenerWithPlainTransactional() {
        BeanInitializationException e = assertThrows(BeanInitializationException.class,
                () -> new SpringApplicationBuilder(AppConfig.class, WrongListener.class).run());

        assertTrue(rootMessage(e).contains("REQUIRES_NEW"), rootMessage(e));
    }

    private static String rootMessage(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return String.valueOf(root.getMessage());
    }
}
