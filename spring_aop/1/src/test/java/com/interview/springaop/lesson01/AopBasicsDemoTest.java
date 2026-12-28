package com.interview.springaop.lesson01;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.interview.springaop.lesson01.AopBasicsDemo.AppConfig;
import com.interview.springaop.lesson01.AopBasicsDemo.AuditAspect;
import com.interview.springaop.lesson01.AopBasicsDemo.LoggingAspect;
import com.interview.springaop.lesson01.AopBasicsDemo.PaymentService;
import java.util.List;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

// Scenario checklist: ZOMBIES (input) + 3 mock moods (good / empty / throws) + verify (times(1) on proceed).
class AopBasicsDemoTest {

    private AnnotationConfigApplicationContext ctx;
    private PaymentService payments;

    @BeforeEach
    void startContainer() {
        AopBasicsDemo.LOG.clear();
        ctx = new AnnotationConfigApplicationContext(
                AppConfig.class, PaymentService.class, LoggingAspect.class, AuditAspect.class);
        payments = ctx.getBean(PaymentService.class);
    }

    @AfterEach
    void closeContainer() {
        ctx.close();
    }

    // ---------- The proxy ----------

    @Test
    @DisplayName("getBean gives a CGLIB proxy (a subclass), not the plain PaymentService")
    void beanIsACglibProxy() {
        assertTrue(AopUtils.isAopProxy(payments));
        assertTrue(AopUtils.isCglibProxy(payments));
        assertTrue(payments.getClass().getName().contains("$$SpringCGLIB$$"));
    }

    // ---------- O: One normal call (happy path) ----------

    @Test
    @DisplayName("Normal call: Around start, Before, method, AfterReturning, After, Around end")
    void normalCallRunsAdviceInOrder() {
        payments.pay("A1", 500);

        assertEquals(List.of(
                "  @Around start: pay[A1, 500]",
                "    @Before: check args [A1, 500]",
                "      PaymentService.pay: charged 500 for A1",
                "    @AfterReturning: save receipt-A1",
                "    @After: always runs, like finally",
                "  @Around end: returned receipt-A1"),
                AopBasicsDemo.LOG);
    }

    // ---------- I: Interface (the contract for the caller does not change) ----------

    @Test
    @DisplayName("The caller still gets the real return value through the proxy")
    void callerGetsTheRealReturnValue() {
        String receipt = payments.pay("A1", 500);

        assertEquals("receipt-A1", receipt);
    }

    // ---------- E: Exception path ----------

    @Test
    @DisplayName("Exception: AfterThrowing and After run, AfterReturning does not, caller still gets the exception")
    void exceptionPathSkipsAfterReturning() {
        assertThrows(IllegalArgumentException.class, () -> payments.pay("A2", 0));   // lambda = Executable.execute(): assertThrows runs it and catches the exception

        assertEquals(List.of(
                "  @Around start: pay[A2, 0]",
                "    @Before: check args [A2, 0]",
                "    @AfterThrowing: alert, amount must be > 0",
                "    @After: always runs, like finally",
                "  @Around end: saw the exception, throw it again"),
                AopBasicsDemo.LOG);
    }

    // ---------- Pointcut picks the methods ----------

    @Test
    @DisplayName("@annotation pointcut: audit runs on refund (marked @Audited), not on pay")
    void auditRunsOnlyOnAnnotatedMethod() {
        payments.refund("A1");
        payments.pay("A1", 500);

        assertEquals("  AUDIT: refund called with [A1]", AopBasicsDemo.LOG.get(0));
        assertEquals(1, AopBasicsDemo.LOG.stream().filter(line -> line.contains("AUDIT")).count());   // lambda = Predicate.test(line): filter calls it once per line and keeps the ones that return true
    }

    // ---------- Z: Zero (a piece is missing, so there is no AOP) ----------

    @Test
    @DisplayName("No @EnableAspectJAutoProxy: no proxy, the aspects never run")
    void noEnableAspectJAutoProxyMeansNoProxy() {
        try (AnnotationConfigApplicationContext noAop = new AnnotationConfigApplicationContext(
                PaymentService.class, LoggingAspect.class, AuditAspect.class)) {
            AopBasicsDemo.LOG.clear();
            PaymentService plain = noAop.getBean(PaymentService.class);

            plain.pay("A1", 500);

            assertFalse(AopUtils.isAopProxy(plain));
            assertEquals(List.of("      PaymentService.pay: charged 500 for A1"), AopBasicsDemo.LOG);
        }
    }

    @Test
    @DisplayName("Aspect is not a bean (like @Aspect without @Component): Spring never sees it")
    void aspectThatIsNotABeanIsIgnored() {
        try (AnnotationConfigApplicationContext noAspect = new AnnotationConfigApplicationContext(
                AppConfig.class, PaymentService.class)) {
            AopBasicsDemo.LOG.clear();

            noAspect.getBean(PaymentService.class).pay("A1", 500);

            assertEquals(List.of("      PaymentService.pay: charged 500 for A1"), AopBasicsDemo.LOG);
        }
    }

    @Test
    @DisplayName("Object made with new (not from Spring): no proxy, so no advice")
    void objectMadeWithNewSkipsAop() {
        PaymentService made = new PaymentService();

        made.pay("A1", 500);

        assertEquals(List.of("      PaymentService.pay: charged 500 for A1"), AopBasicsDemo.LOG);
    }

    // ---------- Unit test of the aspect alone, with a mock ProceedingJoinPoint ----------

    private ProceedingJoinPoint mockCall(String method, Object... args) {
        ProceedingJoinPoint pjp = mock(ProceedingJoinPoint.class);
        Signature signature = mock(Signature.class);
        when(signature.getName()).thenReturn(method);
        when(pjp.getSignature()).thenReturn(signature);
        when(pjp.getArgs()).thenReturn(args);
        return pjp;
    }

    @Test
    @DisplayName("Mock mood 1 (good): @Around calls proceed() exactly once and returns its value")
    void aroundCallsProceedOnceAndReturnsItsValue() throws Throwable {
        ProceedingJoinPoint pjp = mockCall("pay", "A1", 500);
        when(pjp.proceed()).thenReturn("receipt-A1");

        Object result = new LoggingAspect().around(pjp);

        assertEquals("receipt-A1", result);
        verify(pjp, times(1)).proceed();   // twice would mean the customer is charged twice
    }

    @Test
    @DisplayName("Mock mood 2 (empty): proceed() returns null (a void method), @Around passes null back")
    void aroundPassesNullBack() throws Throwable {
        ProceedingJoinPoint pjp = mockCall("refund", "A1");
        when(pjp.proceed()).thenReturn(null);

        Object result = new LoggingAspect().around(pjp);

        assertNull(result);
        assertEquals("  @Around end: returned null", AopBasicsDemo.LOG.get(1));
    }

    @Test
    @DisplayName("Mock mood 3 (throws): @Around logs the exception and throws it again")
    void aroundRethrowsWhenProceedThrows() throws Throwable {
        ProceedingJoinPoint pjp = mockCall("pay", "A2", 0);
        when(pjp.proceed()).thenThrow(new IllegalArgumentException("amount must be > 0"));

        assertThrows(IllegalArgumentException.class, () -> new LoggingAspect().around(pjp));

        assertEquals("  @Around end: saw the exception, throw it again", AopBasicsDemo.LOG.get(1));
    }
}
