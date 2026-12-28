package com.interview.springaop.lesson02;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.interview.springaop.lesson02.ProxyByHandDemo.AuditBeforeAdvice;
import com.interview.springaop.lesson02.ProxyByHandDemo.BigOrderOnly;
import com.interview.springaop.lesson02.ProxyByHandDemo.GetPriceOnly;
import com.interview.springaop.lesson02.ProxyByHandDemo.PriceService;
import com.interview.springaop.lesson02.ProxyByHandDemo.StockService;
import com.interview.springaop.lesson02.ProxyByHandDemo.TimerInterceptor;
import java.lang.reflect.Method;
import java.util.List;
import org.aopalliance.aop.Advice;
import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.aop.support.DefaultPointcutAdvisor;

// Scenario checklist: ZOMBIES (input) + 3 mock moods (good / empty / throws) + verify (incl. never()).
class ProxyByHandDemoTest {

    @BeforeEach
    void clearLog() {
        ProxyByHandDemo.LOG.clear();
    }

    private PriceService proxyWith(Advice... advices) {
        ProxyFactory factory = new ProxyFactory(new StockService());
        for (Advice advice : advices) {
            factory.addAdvice(advice);
        }
        return (PriceService) factory.getProxy();
    }

    // ---------- O: One call through a hand-made chain ----------

    @Test
    @DisplayName("Chain runs in the order of addAdvice: Timer (index 0) wraps Audit (index 1)")
    void chainRunsInTheOrderAdded() {
        proxyWith(new TimerInterceptor(), new AuditBeforeAdvice()).getPrice("TCS");

        assertEquals(List.of(
                "  Timer start: getPrice",
                "    Audit before: getPrice[TCS]",
                "      StockService.getPrice: TCS",
                "  Timer end: returned 100"),
                ProxyByHandDemo.LOG);
    }

    @Test
    @DisplayName("Swap the addAdvice order and the output order swaps too")
    void addAdviceOrderDecidesTheChain() {
        proxyWith(new AuditBeforeAdvice(), new TimerInterceptor()).getPrice("TCS");

        assertEquals("    Audit before: getPrice[TCS]", ProxyByHandDemo.LOG.get(0));
        assertEquals("  Timer start: getPrice", ProxyByHandDemo.LOG.get(1));
    }

    @Test
    @DisplayName("At call time every advice is a MethodInterceptor: MethodBeforeAdvice gets wrapped")
    void beforeAdviceBecomesAnInterceptor() throws Exception {
        ProxyFactory factory = new ProxyFactory(new StockService());
        factory.addAdvice(new TimerInterceptor());
        factory.addAdvice(new AuditBeforeAdvice());

        assertEquals(List.of("TimerInterceptor", "MethodBeforeAdviceInterceptor"), ProxyByHandDemo.chainFor(factory, "getPrice"));
    }

    // ---------- I: Interface (which proxy type, and what you can cast it to) ----------

    @Test
    @DisplayName("Target with an interface: JDK proxy, it is a PriceService but NOT a StockService")
    void interfaceTargetGivesJdkProxy() {
        Object proxy = proxyWith(new TimerInterceptor());

        assertTrue(AopUtils.isJdkDynamicProxy(proxy));
        assertTrue(proxy instanceof PriceService);
        assertFalse(proxy instanceof StockService);
        assertThrows(ClassCastException.class, () -> {   // lambda = Executable.execute(): assertThrows runs it and catches the exception
            StockService cast = (StockService) proxy;
        });
    }

    @Test
    @DisplayName("setProxyTargetClass(true): CGLIB subclass, so it IS a StockService")
    void proxyTargetClassGivesCglib() {
        ProxyFactory factory = new ProxyFactory(new StockService());
        factory.setProxyTargetClass(true);
        factory.addAdvice(new TimerInterceptor());

        Object proxy = factory.getProxy();

        assertTrue(AopUtils.isCglibProxy(proxy));
        assertTrue(proxy instanceof StockService);
    }

    @Test
    @DisplayName("Z: no interfaces told to the factory (book style setTarget): CGLIB")
    void noInterfacesGivesCglib() {
        ProxyFactory factory = new ProxyFactory();
        factory.setTarget(new StockService());
        factory.addAdvice(new TimerInterceptor());

        assertTrue(AopUtils.isCglibProxy(factory.getProxy()));
    }

    // ---------- Static pointcut ----------

    @Test
    @DisplayName("Static pointcut: getPrice gets the timer, buy does not")
    void staticPointcutPicksByMethodName() {
        ProxyFactory factory = new ProxyFactory(new StockService());
        factory.addAdvisor(new DefaultPointcutAdvisor(new GetPriceOnly(), new TimerInterceptor()));
        PriceService proxy = (PriceService) factory.getProxy();

        proxy.buy("INFY", 5);

        assertEquals(List.of("      StockService.buy: 5 x INFY"), ProxyByHandDemo.LOG);
    }

    static class CountingGetPriceOnly extends GetPriceOnly {
        int checks;

        @Override
        public boolean matches(Method method, Class<?> targetClass) {
            checks++;
            return super.matches(method, targetClass);
        }
    }

    @Test
    @DisplayName("M: static pointcut is checked once per method, then remembered (3 calls, 1 check)")
    void staticPointcutIsCheckedOnce() {
        CountingGetPriceOnly pointcut = new CountingGetPriceOnly();
        ProxyFactory factory = new ProxyFactory(new StockService());
        factory.addAdvisor(new DefaultPointcutAdvisor(pointcut, new TimerInterceptor()));
        PriceService proxy = (PriceService) factory.getProxy();

        proxy.getPrice("A");
        proxy.getPrice("B");
        proxy.getPrice("C");

        assertEquals(1, pointcut.checks);
    }

    // ---------- Dynamic pointcut (B: Boundary on quantity 10) ----------

    private PriceService dynamicProxy() {
        ProxyFactory factory = new ProxyFactory(new StockService());
        factory.addAdvisor(new DefaultPointcutAdvisor(new BigOrderOnly(), new TimerInterceptor()));
        return (PriceService) factory.getProxy();
    }

    @Test
    @DisplayName("B: quantity 10 is not big (> 10), so no timer")
    void quantityTenIsNotBig() {
        dynamicProxy().buy("TCS", 10);

        assertEquals(List.of(
                "    dynamic check: quantity 10 > 10? false",
                "      StockService.buy: 10 x TCS"),
                ProxyByHandDemo.LOG);
    }

    @Test
    @DisplayName("B: quantity 11 is big, so the timer runs")
    void quantityElevenGetsTheTimer() {
        dynamicProxy().buy("TCS", 11);

        assertTrue(ProxyByHandDemo.LOG.contains("  Timer start: buy"));
    }

    @Test
    @DisplayName("M: dynamic check runs on EVERY call (3 calls, 3 checks)")
    void dynamicCheckRunsOnEveryCall() {
        PriceService proxy = dynamicProxy();

        proxy.buy("TCS", 5);
        proxy.buy("TCS", 50);
        proxy.buy("TCS", 7);
        // lambda = Predicate.test(line): filter calls it once per line and keeps the ones that return true
        assertEquals(3, ProxyByHandDemo.LOG.stream().filter(line -> line.contains("dynamic check")).count());
    }

    @Test
    @DisplayName("Static part says no (getPrice): the dynamic check never even runs")
    void staticPartSkipsTheDynamicCheck() {
        dynamicProxy().getPrice("TCS");

        assertEquals(List.of("      StockService.getPrice: TCS"), ProxyByHandDemo.LOG);
    }

    // ---------- TimerInterceptor alone, with a mock MethodInvocation ----------

    private MethodInvocation mockInvocation() throws Exception {
        MethodInvocation mi = mock(MethodInvocation.class);
        when(mi.getMethod()).thenReturn(PriceService.class.getMethod("getPrice", String.class));
        return mi;
    }

    @Test
    @DisplayName("Mock mood 1 (good): proceed() is called once and its value is returned")
    void interceptorReturnsWhatProceedGave() throws Throwable {
        MethodInvocation mi = mockInvocation();
        when(mi.proceed()).thenReturn(100);

        Object result = new TimerInterceptor().invoke(mi);

        assertEquals(100, result);
        verify(mi, times(1)).proceed();
    }

    @Test
    @DisplayName("Mock mood 2 (empty): proceed() returns null, the interceptor passes null back")
    void interceptorPassesNullBack() throws Throwable {
        MethodInvocation mi = mockInvocation();
        when(mi.proceed()).thenReturn(null);

        Object result = new TimerInterceptor().invoke(mi);

        assertNull(result);
        assertEquals("  Timer end: returned null", ProxyByHandDemo.LOG.get(1));
    }

    @Test
    @DisplayName("Mock mood 3 (throws): the exception passes through, 'Timer end' never prints")
    void interceptorLetsTheExceptionThrough() throws Throwable {
        MethodInvocation mi = mockInvocation();
        when(mi.proceed()).thenThrow(new IllegalStateException("exchange closed"));

        assertThrows(IllegalStateException.class, () -> new TimerInterceptor().invoke(mi));

        assertEquals(List.of("  Timer start: getPrice"), ProxyByHandDemo.LOG);   // no "Timer end": no finally in the timer
    }
}
