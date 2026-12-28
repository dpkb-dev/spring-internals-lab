package com.interview.springtx.lesson04;

import com.zaxxer.hikari.HikariDataSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

// Lesson 4: a production order flow, "Buy now" to "Order confirmed".
// Rule of the lesson: small transactions around the database work, the slow payment call between them.
public class OrderPaymentDemo {

    static final List<String> LOG = new ArrayList<>();   // demo only: the test reads it

    static void log(String line) {
        LOG.add(line);
        System.out.println(line);
    }

    static class OutOfStockException extends RuntimeException {
        OutOfStockException(String productId) {
            super("no stock for " + productId);
        }
    }

    enum PaymentResult { PAID, DECLINED, UNKNOWN }   // UNKNOWN = timeout: we do not know if the money was taken

    record OrderPaid(long orderId) {
    }

    record OutboxRow(long id, String message) {
    }

    // ===== The payment company (Razorpay, Stripe). Slow, on the network, and not part of our database =====
    @Component
    static class PaymentGateway {
        final Deque<PaymentResult> script = new ArrayDeque<>();   // demo only: the next answers; empty = PAID
        private final HikariDataSource pool;
        int calls = 0;

        PaymentGateway(HikariDataSource pool) {
            this.pool = pool;
        }

        PaymentResult charge(String requestKey, long amount) {
            calls++;
            log("    payment call " + amount + ", DB connections held meanwhile: " + pool.getHikariPoolMXBean().getActiveConnections());
            return script.isEmpty() ? PaymentResult.PAID : script.poll();
        }
    }

    // ===== Kafka stand-in =====
    @Component
    static class MessageBroker {
        boolean down = false;   // demo only
        final List<String> received = new ArrayList<>();

        void send(String message) {
            if (down) {
                throw new IllegalStateException("broker is down");
            }
            received.add(message);
        }
    }

    // ===== SQL only =====
    @Repository
    static class OrderRepository {
        private final JdbcClient jdbc;

        OrderRepository(JdbcClient jdbc) {
            this.jdbc = jdbc;
        }

        long insertOrder(String requestKey, String productId, long amount) {
            GeneratedKeyHolder key = new GeneratedKeyHolder();
            jdbc.sql("INSERT INTO orders (request_key, product_id, amount, status) VALUES (?, ?, ?, 'PENDING')")
                    .params(requestKey, productId, amount)
                    .update(key, "id");
            return key.getKeyAs(Long.class);
        }

        // Changes the status only if the order is still PENDING. Returns 1 if we changed it, 0 if someone already did
        int closePending(long orderId, String status) {
            return jdbc.sql("UPDATE orders SET status = ? WHERE id = ? AND status = 'PENDING'").params(status, orderId).update();
        }

        String status(String requestKey) {
            return jdbc.sql("SELECT status FROM orders WHERE request_key = ?").param(requestKey).query(String.class).single();
        }

        int takeStock(String productId) {
            return jdbc.sql("UPDATE product SET stock = stock - 1 WHERE id = ? AND stock > 0").param(productId).update();
        }

        void putStockBack(long orderId) {
            jdbc.sql("UPDATE product SET stock = stock + 1 WHERE id = (SELECT product_id FROM orders WHERE id = ?)")
                    .param(orderId)
                    .update();
        }

        long stock(String productId) {
            return jdbc.sql("SELECT stock FROM product WHERE id = ?").param(productId).query(Long.class).single();
        }

        void insertOutbox(String message) {
            jdbc.sql("INSERT INTO outbox (message) VALUES (?)").param(message).update();
        }

        List<OutboxRow> unsentOutbox() {
            return jdbc.sql("SELECT id, message FROM outbox WHERE sent = FALSE ORDER BY id")
                    .query((rs, rowNum) -> new OutboxRow(rs.getLong("id"), rs.getString("message")))   // lambda = RowMapper.mapRow(rs, rowNum): called once per row
                    .list();
        }

        void markSent(long outboxId) {
            jdbc.sql("UPDATE outbox SET sent = TRUE WHERE id = ?").param(outboxId).update();
        }

        // Demo only
        void reset(long stock) {
            jdbc.sql("DELETE FROM outbox").update();
            jdbc.sql("DELETE FROM orders").update();
            jdbc.sql("DELETE FROM product").update();
            jdbc.sql("INSERT INTO product (id, price, stock, version) VALUES ('phone', 100, ?, 0)").param(stock).update();
        }
    }

    // ===== All transactions live here, and every one is short: database work only =====
    @Service
    static class OrderService {
        private final OrderRepository orders;
        private final ApplicationEventPublisher events;

        OrderService(OrderRepository orders, ApplicationEventPublisher events) {
            this.orders = orders;
            this.events = events;
        }

        // Transaction 1: order row + stock, together
        @Transactional(timeout = 3)   // seconds: a stuck query must not hold a connection for ever
        public long reserve(String requestKey, String productId, long amount) {
            long orderId = orders.insertOrder(requestKey, productId, amount);   // a second click fails here: the key is UNIQUE
            int rows = orders.takeStock(productId);
            if (rows == 0) {
                throw new OutOfStockException(productId);   // unchecked: the order row is rolled back too
            }
            return orderId;
        }

        // Transaction 2, when the payment worked: status + outbox row, together
        @Transactional(timeout = 3)
        public void markPaid(long orderId) {
            if (orders.closePending(orderId, "PAID") == 0) {
                return;
            }
            orders.insertOutbox("OrderPaid " + orderId);
            events.publishEvent(new OrderPaid(orderId));
        }

        // Transaction 2, when the payment was declined: status + stock back, together
        @Transactional(timeout = 3)
        public void markFailed(long orderId) {
            if (orders.closePending(orderId, "FAILED") == 0) {
                return;
            }
            orders.putStockBack(orderId);
        }

        @Transactional(readOnly = true)   // only reads: says so to the driver and to the next developer
        public String status(String requestKey) {
            return orders.status(requestKey);
        }
    }

    // ===== The flow. NOT @Transactional on purpose =====
    @Service
    static class CheckoutService {
        private final OrderService orders;
        private final PaymentGateway gateway;

        CheckoutService(OrderService orders, PaymentGateway gateway) {
            this.orders = orders;
            this.gateway = gateway;
        }

        String buy(String requestKey, String productId, long amount) {
            long orderId;
            try {
                orderId = orders.reserve(requestKey, productId, amount);
            } catch (DuplicateKeyException e) {
                return "ALREADY PLACED, status " + orders.status(requestKey);
            }

            PaymentResult result = gateway.charge(requestKey, amount);   // no transaction is open here

            switch (result) {
                case PAID -> orders.markPaid(orderId);
                case DECLINED -> orders.markFailed(orderId);
                case UNKNOWN -> log("    no answer from the bank: order stays PENDING, a job asks again later");
            }
            return orders.status(requestKey);
        }

        // TRAP: one big transaction around the slow payment call
        @Transactional
        public String buyInOneBigTransaction(String requestKey, String productId, long amount) {
            long orderId = orders.reserve(requestKey, productId, amount);
            gateway.charge(requestKey, amount);
            orders.markPaid(orderId);
            return "PAID";
        }
    }

    // ===== Runs only after COMMIT. Good for work we can afford to lose, like a mail =====
    @Component
    static class MailListener {

        @TransactionalEventListener   // default phase = AFTER_COMMIT
        void sendMail(OrderPaid event) {
            log("    mail: order confirmed");
        }
    }

    // ===== Sends what the outbox table still holds. In production: @Scheduled, every few seconds =====
    @Component
    static class OutboxPublisher {
        private final OrderRepository orders;
        private final MessageBroker broker;

        OutboxPublisher(OrderRepository orders, MessageBroker broker) {
            this.orders = orders;
            this.broker = broker;
        }

        int sendPending() {
            int sent = 0;
            for (OutboxRow row : orders.unsentOutbox()) {
                try {
                    broker.send(row.message());
                } catch (IllegalStateException e) {
                    return sent;   // the row stays unsent, so the next run tries it again
                }
                orders.markSent(row.id());
                sent++;
            }
            return sent;
        }
    }

    @Configuration
    @EnableAutoConfiguration
    @Import({PaymentGateway.class, MessageBroker.class, OrderRepository.class, OrderService.class,
            CheckoutService.class, MailListener.class, OutboxPublisher.class})
    static class AppConfig {
    }

    public static void main(String[] args) {
        try (var ctx = SpringApplication.run(AppConfig.class, args)) {   // var = ConfigurableApplicationContext
            OrderRepository db = ctx.getBean(OrderRepository.class);
            CheckoutService checkout = ctx.getBean(CheckoutService.class);
            PaymentGateway gateway = ctx.getBean(PaymentGateway.class);
            MessageBroker broker = ctx.getBean(MessageBroker.class);
            OutboxPublisher outbox = ctx.getBean(OutboxPublisher.class);
            db.reset(5);

            log("A normal order");
            log("    " + checkout.buy("click-1", "phone", 100) + ", stock " + db.stock("phone"));

            log("B the customer clicks Pay again (same request key)");
            log("    " + checkout.buy("click-1", "phone", 100) + ", stock " + db.stock("phone") + ", payment calls so far " + gateway.calls);

            log("C payment declined");
            gateway.script.add(PaymentResult.DECLINED);
            log("    " + checkout.buy("click-2", "phone", 100) + ", stock " + db.stock("phone"));

            log("D payment times out");
            gateway.script.add(PaymentResult.UNKNOWN);
            log("    " + checkout.buy("click-3", "phone", 100) + ", stock " + db.stock("phone"));

            log("E outbox: broker down, then up");
            broker.down = true;
            log("    sent " + outbox.sendPending() + ", waiting " + db.unsentOutbox().size());
            broker.down = false;
            log("    sent " + outbox.sendPending() + ", waiting " + db.unsentOutbox().size() + ", broker got " + broker.received);

            log("F TRAP: payment call inside one big transaction");
            log("    " + checkout.buyInOneBigTransaction("click-4", "phone", 100));
        }
    }
}
