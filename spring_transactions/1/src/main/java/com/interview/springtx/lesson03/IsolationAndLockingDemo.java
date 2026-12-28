package com.interview.springtx.lesson03;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

// Lesson 3: two customers at the same time.
// Part 1 (isolation): how much of the other customer's work can I see? Part 2 (locking): who gets the last phone?
public class IsolationAndLockingDemo {

    static void log(String line) {
        System.out.println(line);
    }

    record Product(String id, long price, long stock, long version) {
    }

    // ===== SQL only =====
    @Repository
    static class ProductRepository {
        private final JdbcClient jdbc;

        ProductRepository(JdbcClient jdbc) {
            this.jdbc = jdbc;
        }

        Product find(String id) {
            return jdbc.sql("SELECT * FROM product WHERE id = ?").param(id).query(Product.class).single();
        }

        // The row stays locked until our transaction ends; another FOR UPDATE on it must wait
        Product findForUpdate(String id) {
            return jdbc.sql("SELECT * FROM product WHERE id = ? FOR UPDATE").param(id).query(Product.class).single();
        }

        long count() {
            return jdbc.sql("SELECT COUNT(*) FROM product").query(Long.class).single();
        }

        void insert(String id, long price) {
            jdbc.sql("INSERT INTO product (id, price, stock, version) VALUES (?, ?, 1, 0)").params(id, price).update();
        }

        void setPrice(String id, long price) {
            jdbc.sql("UPDATE product SET price = ? WHERE id = ?").params(price, id).update();
        }

        void setStock(String id, long stock) {
            jdbc.sql("UPDATE product SET stock = ? WHERE id = ?").params(stock, id).update();
        }

        // Check and change in ONE statement: the database does both while it holds the row
        int takeOne(String id) {
            return jdbc.sql("UPDATE product SET stock = stock - 1 WHERE id = ? AND stock > 0").param(id).update();
        }

        // Works only if nobody changed the row since we read it
        int setStockIfSameVersion(String id, long stock, long version) {
            return jdbc.sql("UPDATE product SET stock = ?, version = version + 1 WHERE id = ? AND version = ?")
                    .params(stock, id, version)
                    .update();
        }

        void addSale(String customer) {
            jdbc.sql("INSERT INTO sale (customer) VALUES (?)").param(customer).update();
        }

        long sales() {
            return jdbc.sql("SELECT COUNT(*) FROM sale").query(Long.class).single();
        }

        // Demo only: one phone, price 100, stock 1
        void reset() {
            jdbc.sql("DELETE FROM sale").update();
            jdbc.sql("DELETE FROM product").update();
            insert("phone", 100);
        }
    }

    // ===== Part 1: two users in one thread. Each template opens its own transaction (REQUIRES_NEW) =====
    @Component
    static class IsolationLab {
        private final ProductRepository products;
        private final PlatformTransactionManager txManager;

        IsolationLab(ProductRepository products, PlatformTransactionManager txManager) {
            this.products = products;
            this.txManager = txManager;
        }

        private TransactionTemplate user(int isolation) {
            TransactionTemplate template = new TransactionTemplate(txManager);
            template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            template.setIsolationLevel(isolation);
            return template;
        }

        // The seller writes 1 but has not committed. What price does the customer see?
        String dirtyRead(int customerIsolation) {
            TransactionTemplate seller = user(TransactionDefinition.ISOLATION_READ_COMMITTED);
            TransactionTemplate customer = user(customerIsolation);
            return seller.execute(sellerTx -> {   // lambda = TransactionCallback.doInTransaction(status): runs inside the seller's transaction
                products.setPrice("phone", 1);
                Long seen = customer.execute(customerTx -> products.find("phone").price());   // same interface, the customer's own transaction
                sellerTx.setRollbackOnly();   // typing mistake: the price 1 never becomes real
                return "customer sees " + seen;
            });
        }

        // The customer reads the price twice; the seller commits a new price in between
        String readTwice(int customerIsolation) {
            TransactionTemplate customer = user(customerIsolation);
            TransactionTemplate seller = user(TransactionDefinition.ISOLATION_READ_COMMITTED);
            return customer.execute(customerTx -> {
                long first = products.find("phone").price();
                seller.executeWithoutResult(sellerTx -> products.setPrice("phone", 120));   // lambda = Consumer.accept(status): same job, but returns nothing
                long second = products.find("phone").price();
                return first + " then " + second;
            });
        }

        // The customer counts rows twice; the seller adds a row in between
        String countTwice(int customerIsolation) {
            TransactionTemplate customer = user(customerIsolation);
            TransactionTemplate seller = user(TransactionDefinition.ISOLATION_READ_COMMITTED);
            return customer.execute(customerTx -> {
                long first = products.count();
                seller.executeWithoutResult(sellerTx -> products.insert("laptop", 500));
                long second = products.count();
                return first + " then " + second;
            });
        }
    }

    // ===== Part 2: four ways to sell the last phone =====
    @Service
    static class SaleService {
        private final ProductRepository products;

        SaleService(ProductRepository products) {
            this.products = products;
        }

        // C. TRAP: read, then write. afterRead is the moment the other customer slips in
        @Transactional
        public String buyNaive(String customer, Runnable afterRead) {
            Product phone = products.find("phone");
            afterRead.run();
            if (phone.stock() == 0) {
                return "OUT OF STOCK";
            }
            products.setStock("phone", phone.stock() - 1);
            products.addSale(customer);
            return "SOLD";
        }

        // D. Fix 1: atomic update
        @Transactional
        public String buyAtomic(String customer) {
            int rows = products.takeOne("phone");
            if (rows == 0) {
                return "OUT OF STOCK";
            }
            products.addSale(customer);
            return "SOLD";
        }

        // E. Fix 2: optimistic lock. No waiting; whoever comes second gets an error
        @Transactional
        public String buyOptimistic(String customer, Runnable afterRead) {
            Product phone = products.find("phone");
            afterRead.run();
            if (phone.stock() == 0) {
                return "OUT OF STOCK";
            }
            int rows = products.setStockIfSameVersion("phone", phone.stock() - 1, phone.version());
            if (rows == 0) {
                throw new OptimisticLockingFailureException("someone changed the phone row first");
            }
            products.addSale(customer);
            return "SOLD";
        }

        // F. Fix 3: pessimistic lock. Whoever comes second waits at the SELECT
        @Transactional
        public String buyPessimistic(String customer) {
            Product phone = products.findForUpdate("phone");
            if (phone.stock() == 0) {
                return "OUT OF STOCK";
            }
            products.setStock("phone", phone.stock() - 1);
            products.addSale(customer);
            return "SOLD";
        }
    }

    // ===== Retry lives OUTSIDE the transaction, in another bean, so every try gets a fresh transaction =====
    @Service
    static class CheckoutService {
        private final SaleService sale;

        CheckoutService(SaleService sale) {
            this.sale = sale;
        }

        String buyWithRetry(String customer, Runnable afterRead) {
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    return sale.buyOptimistic(customer, afterRead);
                } catch (OptimisticLockingFailureException e) {
                    log("    try " + attempt + " lost the race, trying again");
                }
            }
            return "PLEASE TRY AGAIN";
        }
    }

    @Configuration
    @EnableAutoConfiguration
    @Import({ProductRepository.class, IsolationLab.class, SaleService.class, CheckoutService.class})
    static class AppConfig {
    }

    // Demo only: the first two callers wait for each other here, so both have read before anyone writes.
    // Later callers (a retry) pass straight through.
    static Runnable bothHaveRead() {
        CyclicBarrier barrier = new CyclicBarrier(2);
        AtomicInteger callers = new AtomicInteger();
        return () -> {   // lambda = Runnable.run(): the buy method calls it right after its SELECT
            if (callers.incrementAndGet() > 2) {
                return;
            }
            try {
                barrier.await(5, TimeUnit.SECONDS);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        };
    }

    // Two customers on two threads. Returns what each of them got
    static List<String> race(Callable<String> asha, Callable<String> bala) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<String> results = new ArrayList<>();
            for (Future<String> future : pool.invokeAll(List.of(asha, bala))) {
                try {
                    results.add(future.get());
                } catch (ExecutionException e) {
                    results.add(e.getCause().getClass().getSimpleName());
                }
            }
            results.sort(null);   // who wins is random, so sort the answers
            return results;
        } finally {
            pool.shutdown();
        }
    }

    public static void main(String[] args) throws InterruptedException {
        try (var ctx = SpringApplication.run(AppConfig.class, args)) {   // var = ConfigurableApplicationContext
            ProductRepository products = ctx.getBean(ProductRepository.class);
            IsolationLab lab = ctx.getBean(IsolationLab.class);
            SaleService sale = ctx.getBean(SaleService.class);
            CheckoutService checkout = ctx.getBean(CheckoutService.class);

            log("PART 1: what do I see of the other user's work?");
            products.reset();
            log("A1 READ_UNCOMMITTED, uncommitted price 1: " + lab.dirtyRead(TransactionDefinition.ISOLATION_READ_UNCOMMITTED));
            products.reset();
            log("A2 READ_COMMITTED,   uncommitted price 1: " + lab.dirtyRead(TransactionDefinition.ISOLATION_READ_COMMITTED));
            products.reset();
            log("B1 READ_COMMITTED,   read twice:  price " + lab.readTwice(TransactionDefinition.ISOLATION_READ_COMMITTED));
            products.reset();
            log("B2 REPEATABLE_READ,  read twice:  price " + lab.readTwice(TransactionDefinition.ISOLATION_REPEATABLE_READ));
            products.reset();
            log("B3 READ_COMMITTED,   count twice: rows " + lab.countTwice(TransactionDefinition.ISOLATION_READ_COMMITTED));

            log("PART 2: one phone, two customers");
            products.reset();
            Runnable gate = bothHaveRead();
            // every () -> below: lambda = Callable.call(): a pool thread runs it, one thread per customer
            log("C naive:       " + race(() -> sale.buyNaive("asha", gate), () -> sale.buyNaive("bala", gate))
                    + ", sales=" + products.sales());
            products.reset();
            log("D atomic:      " + race(() -> sale.buyAtomic("asha"), () -> sale.buyAtomic("bala"))
                    + ", sales=" + products.sales());
            products.reset();
            Runnable gate2 = bothHaveRead();
            log("E1 optimistic: " + race(() -> sale.buyOptimistic("asha", gate2), () -> sale.buyOptimistic("bala", gate2))
                    + ", sales=" + products.sales());
            products.reset();
            Runnable gate3 = bothHaveRead();
            log("E2 optimistic + retry: " + race(() -> checkout.buyWithRetry("asha", gate3), () -> checkout.buyWithRetry("bala", gate3))
                    + ", sales=" + products.sales());
            products.reset();
            log("F pessimistic: " + race(() -> sale.buyPessimistic("asha"), () -> sale.buyPessimistic("bala"))
                    + ", sales=" + products.sales());
        }
    }
}
