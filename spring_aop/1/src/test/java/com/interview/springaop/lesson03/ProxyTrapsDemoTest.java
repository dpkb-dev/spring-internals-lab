package com.interview.springaop.lesson03;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.interview.springaop.lesson03.ProxyTrapsDemo.AppConfig;
import com.interview.springaop.lesson03.ProxyTrapsDemo.InvoiceService;
import com.interview.springaop.lesson03.ProxyTrapsDemo.LoggedAspect;
import com.interview.springaop.lesson03.ProxyTrapsDemo.OrderService;
import com.interview.springaop.lesson03.ProxyTrapsDemo.SecurityAspect;
import java.util.List;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.core.annotation.Order;

// Scenario checklist: ZOMBIES (input) + 3 mock moods (good / empty / throws) + verify (times(1) on proceed).
class ProxyTrapsDemoTest {

    private AnnotationConfigApplicationContext ctx;
    private OrderService orders;

    @BeforeEach
    void startContainer() {
        ProxyTrapsDemo.LOG.clear();
        ctx = new AnnotationConfigApplicationContext(
                AppConfig.class, InvoiceService.class, OrderService.class, SecurityAspect.class, LoggedAspect.class);
        orders = ctx.getBean(OrderService.class);
    }

    @AfterEach
    void closeContainer() {
        ctx.close();
    }

    // ---------- Trap 1: self-invocation ----------

    @Test
    @DisplayName("Self-call: placeOrder is logged, the inner this.sendInvoice() is NOT")
    void selfCallSkipsTheProxy() {
        orders.placeOrder("A1");

        assertEquals(List.of(
                "    LOG: placeOrder",
                "      OrderService.placeOrder A1",
                "      OrderService.sendInvoice A1"),
                ProxyTrapsDemo.LOG);
    }

    @Test
    @DisplayName("The same sendInvoice IS logged when the call comes from outside")
    void sameMethodFromOutsideIsLogged() {
        orders.sendInvoice("A2");

        assertEquals("    LOG: sendInvoice", ProxyTrapsDemo.LOG.get(0));
    }

    @Test
    @DisplayName("Fix 1: AopContext.currentProxy() sends the inner call through the proxy")
    void fixOneCurrentProxy() {
        orders.placeOrderViaProxy("A3");

        assertTrue(ProxyTrapsDemo.LOG.contains("    LOG: sendInvoice"));
    }

    @Configuration
    @EnableAspectJAutoProxy
    static class NoExposeConfig {
    }

    @Test
    @DisplayName("E: fix 1 without exposeProxy = true fails with IllegalStateException")
    void fixOneNeedsExposeProxy() {
        try (AnnotationConfigApplicationContext noExpose = new AnnotationConfigApplicationContext(
                NoExposeConfig.class, InvoiceService.class, OrderService.class, LoggedAspect.class)) {
            OrderService service = noExpose.getBean(OrderService.class);
            // lambda = Executable.execute(): assertThrows runs it and catches the exception
            assertThrows(IllegalStateException.class, () -> service.placeOrderViaProxy("A3"));
        }
    }

    @Test
    @DisplayName("Fix 2: moving the work to another bean puts the call through that bean's proxy")
    void fixTwoOtherBean() {
        orders.placeOrderViaOtherBean("A4");

        assertEquals(List.of(
                "      OrderService.placeOrderViaOtherBean A4",
                "    LOG: send",
                "      InvoiceService.send A4"),
                ProxyTrapsDemo.LOG);
    }

    // ---------- Trap 2: final method on a CGLIB proxy ----------

    @Test
    @DisplayName("final method: no advice, and it runs on the proxy object, whose fields are null")
    void finalMethodRunsOnTheProxyObject() {
        String result = orders.finalMethod();

        assertEquals("invoices field = null", result);
        assertFalse(ProxyTrapsDemo.LOG.contains("    LOG: finalMethod"));
    }

    @Test
    @DisplayName("The same final method on the real object sees the injected field")
    void finalMethodOnTheRealObjectWorks() {
        OrderService real = new OrderService(new InvoiceService());

        assertEquals("invoices field = InvoiceService@bean", real.finalMethod());
    }

    // ---------- Trap 3: order of two aspects ----------

    @Test
    @DisplayName("@Order(1) Security is the outer layer, @Order(2) Log runs inside it")
    void smallerOrderIsTheOuterLayer() {
        orders.refund("A5");

        assertEquals(List.of(
                "  SECURITY start: refund",
                "    LOG: refund",
                "      OrderService.refund A5",
                "  SECURITY end: refund"),
                ProxyTrapsDemo.LOG);
    }

    @Aspect
    @Order(3)
    static class LateSecurityAspect {

        @Around("execution(* com.interview.springaop.lesson03.ProxyTrapsDemo.OrderService.refund(..))")
        Object check(ProceedingJoinPoint pjp) throws Throwable {
            ProxyTrapsDemo.log("  LATE SECURITY start");
            return pjp.proceed();
        }
    }

    @Test
    @DisplayName("Give security a bigger number (3) than logging (2): now the log runs first")
    void biggerOrderRunsInside() {
        try (AnnotationConfigApplicationContext late = new AnnotationConfigApplicationContext(
                AppConfig.class, InvoiceService.class, OrderService.class, LateSecurityAspect.class, LoggedAspect.class)) {
            ProxyTrapsDemo.LOG.clear();

            late.getBean(OrderService.class).refund("A5");

            assertEquals("    LOG: refund", ProxyTrapsDemo.LOG.get(0));
            assertEquals("  LATE SECURITY start", ProxyTrapsDemo.LOG.get(1));
        }
    }

    // ---------- SecurityAspect alone, with a mock ProceedingJoinPoint ----------

    private ProceedingJoinPoint mockRefund() {
        ProceedingJoinPoint pjp = mock(ProceedingJoinPoint.class);
        Signature signature = mock(Signature.class);
        when(signature.getName()).thenReturn("refund");
        when(pjp.getSignature()).thenReturn(signature);
        return pjp;
    }

    @Test
    @DisplayName("Mock mood 1 (good): proceed() once, its value is returned")
    void securityReturnsWhatProceedGave() throws Throwable {
        ProceedingJoinPoint pjp = mockRefund();
        when(pjp.proceed()).thenReturn("ok");

        Object result = new SecurityAspect().check(pjp);

        assertEquals("ok", result);
        verify(pjp, times(1)).proceed();
    }

    @Test
    @DisplayName("Mock mood 2 (empty): a void method gives null, the aspect passes null back")
    void securityPassesNullBack() throws Throwable {
        ProceedingJoinPoint pjp = mockRefund();
        when(pjp.proceed()).thenReturn(null);

        assertNull(new SecurityAspect().check(pjp));
    }

    @Test
    @DisplayName("Mock mood 3 (throws): the exception passes through, 'SECURITY end' never prints")
    void securityLetsTheExceptionThrough() throws Throwable {
        ProceedingJoinPoint pjp = mockRefund();
        when(pjp.proceed()).thenThrow(new IllegalStateException("refund blocked"));

        assertThrows(IllegalStateException.class, () -> new SecurityAspect().check(pjp));

        assertEquals(List.of("  SECURITY start: refund"), ProxyTrapsDemo.LOG);
    }
}
