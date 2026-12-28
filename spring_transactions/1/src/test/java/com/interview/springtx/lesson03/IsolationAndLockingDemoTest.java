package com.interview.springtx.lesson03;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED;
import static org.springframework.transaction.TransactionDefinition.ISOLATION_READ_UNCOMMITTED;
import static org.springframework.transaction.TransactionDefinition.ISOLATION_REPEATABLE_READ;

import com.interview.springtx.lesson03.IsolationAndLockingDemo.AppConfig;
import com.interview.springtx.lesson03.IsolationAndLockingDemo.CheckoutService;
import com.interview.springtx.lesson03.IsolationAndLockingDemo.IsolationLab;
import com.interview.springtx.lesson03.IsolationAndLockingDemo.ProductRepository;
import com.interview.springtx.lesson03.IsolationAndLockingDemo.SaleService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

// Race tests: two threads, then count the sales in the database. No Thread.sleep: a barrier makes both read first.
@SpringBootTest(classes = AppConfig.class)
class IsolationAndLockingDemoTest {

    @Autowired
    private ProductRepository products;

    @Autowired
    private IsolationLab lab;

    @Autowired
    private SaleService sale;

    @Autowired
    private CheckoutService checkout;

    @Autowired
    private TransactionTemplate tx;

    @BeforeEach
    void onePhoneInStock() {
        products.reset();
    }

    // ---------- My rules: write these at work ----------

    @Test
    @DisplayName("O: the last phone is sold, stock becomes 0")
    void sellsTheLastPhone() {
        assertEquals("SOLD", sale.buyAtomic("asha"));

        assertEquals(0, products.find("phone").stock());
        assertEquals(1, products.sales());
    }

    @Test
    @DisplayName("Z: stock 0, nobody can buy, and no sale row is written")
    void nothingToSell() {
        products.setStock("phone", 0);

        assertEquals("OUT OF STOCK", sale.buyAtomic("asha"));
        // lambda = Runnable.run(), an empty one: "after the read, do nothing"
        assertEquals("OUT OF STOCK", sale.buyOptimistic("asha", () -> { }));
        assertEquals("OUT OF STOCK", sale.buyPessimistic("asha"));
        assertEquals(0, products.sales());
    }

    @RepeatedTest(5)
    @DisplayName("M: two customers, atomic update: exactly one sale")
    void atomicSellsOnce() throws InterruptedException {
        // lambda = Callable.call(): a pool thread runs it
        List<String> results = IsolationAndLockingDemo.race(() -> sale.buyAtomic("asha"), () -> sale.buyAtomic("bala"));

        assertEquals(List.of("OUT OF STOCK", "SOLD"), results);
        assertEquals(1, products.sales());
    }

    @RepeatedTest(5)
    @DisplayName("M: two customers, optimistic lock + retry: exactly one sale")
    void optimisticWithRetrySellsOnce() throws InterruptedException {
        Runnable gate = IsolationAndLockingDemo.bothHaveRead();

        List<String> results = IsolationAndLockingDemo.race(
                () -> checkout.buyWithRetry("asha", gate), () -> checkout.buyWithRetry("bala", gate));

        assertEquals(List.of("OUT OF STOCK", "SOLD"), results);
        assertEquals(1, products.sales());
    }

    @RepeatedTest(5)
    @DisplayName("M: two customers, SELECT FOR UPDATE: exactly one sale")
    void pessimisticSellsOnce() throws InterruptedException {
        List<String> results = IsolationAndLockingDemo.race(() -> sale.buyPessimistic("asha"), () -> sale.buyPessimistic("bala"));

        assertEquals(List.of("OUT OF STOCK", "SOLD"), results);
        assertEquals(1, products.sales());
    }

    @Test
    @DisplayName("Mock mood throws, 3 times: the retry stops after 3 tries")
    void retryGivesUpAfterThree() {
        SaleService unlucky = mock(SaleService.class);
        when(unlucky.buyOptimistic(anyString(), any())).thenThrow(new OptimisticLockingFailureException("lost"));

        assertEquals("PLEASE TRY AGAIN", new CheckoutService(unlucky).buyWithRetry("asha", () -> { }));

        verify(unlucky, times(3)).buyOptimistic(anyString(), any());
    }

    // ---------- The database's behaviour: here to learn it ----------

    @Test
    @DisplayName("Dirty read: only READ_UNCOMMITTED sees a price that never becomes real")
    void dirtyRead() {
        assertEquals("customer sees 1", lab.dirtyRead(ISOLATION_READ_UNCOMMITTED));
        assertEquals("customer sees 100", lab.dirtyRead(ISOLATION_READ_COMMITTED));
        assertEquals(100, products.find("phone").price());
    }

    @Test
    @DisplayName("Non-repeatable read: READ_COMMITTED sees the new price")
    void readCommittedSeesTheNewPrice() {
        assertEquals("100 then 120", lab.readTwice(ISOLATION_READ_COMMITTED));
    }

    @Test
    @DisplayName("Non-repeatable read: REPEATABLE_READ keeps the first price")
    void repeatableReadKeepsTheFirstPrice() {
        assertEquals("100 then 100", lab.readTwice(ISOLATION_REPEATABLE_READ));
    }

    @Test
    @DisplayName("Phantom: READ_COMMITTED counts a row that was not there before")
    void readCommittedSeesTheNewRow() {
        assertEquals("1 then 2", lab.countTwice(ISOLATION_READ_COMMITTED));
    }

    @Test
    @DisplayName("Trap C: read, then write: one phone, two sales")
    void naiveSellsTwice() throws InterruptedException {
        Runnable gate = IsolationAndLockingDemo.bothHaveRead();

        List<String> results = IsolationAndLockingDemo.race(() -> sale.buyNaive("asha", gate), () -> sale.buyNaive("bala", gate));

        assertEquals(List.of("SOLD", "SOLD"), results);
        assertEquals(2, products.sales());
    }

    @Test
    @DisplayName("Optimistic lock without a retry: the second customer gets the exception")
    void optimisticLoserGetsAnException() throws InterruptedException {
        Runnable gate = IsolationAndLockingDemo.bothHaveRead();

        List<String> results = IsolationAndLockingDemo.race(
                () -> sale.buyOptimistic("asha", gate), () -> sale.buyOptimistic("bala", gate));

        assertEquals(List.of("OptimisticLockingFailureException", "SOLD"), results);
    }

    private String lockBoth(String first, String second, Runnable afterFirstLock) {
        return tx.execute(status -> {   // lambda = TransactionCallback.doInTransaction(status)
            products.findForUpdate(first);
            afterFirstLock.run();
            products.findForUpdate(second);
            return "OK";
        });
    }

    @Test
    @DisplayName("Deadlock: two transactions lock the same two rows in opposite order, the database kills one")
    void oppositeLockOrderDeadlocks() throws InterruptedException {
        products.insert("laptop", 500);
        Runnable gate = IsolationAndLockingDemo.bothHaveRead();

        List<String> results = IsolationAndLockingDemo.race(
                () -> lockBoth("phone", "laptop", gate), () -> lockBoth("laptop", "phone", gate));

        assertEquals("OK", results.get(1));
        assertTrue(results.get(0).endsWith("LockException"), results.toString());
    }

    @Test
    @DisplayName("Deadlock fix: both lock in the same order, both finish")
    void sameLockOrderWorks() throws InterruptedException {
        products.insert("laptop", 500);

        List<String> results = IsolationAndLockingDemo.race(
                () -> lockBoth("laptop", "phone", () -> { }), () -> lockBoth("laptop", "phone", () -> { }));

        assertEquals(List.of("OK", "OK"), results);
    }

    @Test
    @DisplayName("The version check: a stale version changes 0 rows")
    void staleVersionChangesNothing() {
        assertEquals(1, products.setStockIfSameVersion("phone", 0, 0));
        assertEquals(0, products.setStockIfSameVersion("phone", 0, 0));
        assertThrows(OptimisticLockingFailureException.class,
                // the row changes after our read, on the same thread: no race needed to test the rule
                () -> {
                    products.reset();
                    sale.buyOptimistic("asha", () -> products.setStockIfSameVersion("phone", 1, 0));
                });
    }
}
