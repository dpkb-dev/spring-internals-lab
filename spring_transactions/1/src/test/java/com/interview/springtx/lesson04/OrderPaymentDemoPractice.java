package com.interview.springtx.lesson04;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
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

// Testing gym, Drill 18 (Level 3). Guide: revision/testing-gym.md, section "Drill 18".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=OrderPaymentDemoPractice
// Answer key: OrderPaymentDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
@SpringBootTest(classes = AppConfig.class)
class OrderPaymentDemoPractice {

    // My ZOMBIES list. Write one line per test, then ask Step 0 for each: my rule, or Spring's feature?
    // Z:
    // O:
    // M:
    // B:
    // I:
    // E:
    // Mock moods (good / empty / throws):

    // Two levels: A) the flow with the real database (fields below), B) new CheckoutService(mock, mock) for the 3 payment answers.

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

    @BeforeEach
    void freshShop() {
        db.reset(5);
        gateway.script.clear();
        gateway.calls = 0;
        broker.down = false;
        broker.received.clear();
        OrderPaymentDemo.LOG.clear();
    }

    @Test
    void deleteMeWhenYouStart() {
        fail("Write your list above, then one @Test per line. Delete this method.");
    }
}
