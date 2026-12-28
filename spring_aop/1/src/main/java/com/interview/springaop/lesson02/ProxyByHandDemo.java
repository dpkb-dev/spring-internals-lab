package com.interview.springaop.lesson02;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.aop.Advisor;
import org.springframework.aop.MethodBeforeAdvice;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.DynamicMethodMatcherPointcut;
import org.springframework.aop.support.StaticMethodMatcherPointcut;

// Lesson 2: what Spring does inside, done by hand (AOP book pages 12-32).
// No container here: we build the proxies ourselves with ProxyFactory, the same class Spring uses.
public class ProxyByHandDemo {

    static final List<String> LOG = new ArrayList<>();   // demo only: records the order of calls for the test

    static void log(String line) {
        LOG.add(line);
        System.out.println(line);
    }

    // ===== The contract and the target (the book's BSE stock example) =====
    interface PriceService {
        int getPrice(String symbol);

        int buy(String symbol, int quantity);
    }

    static class StockService implements PriceService {

        @Override
        public int getPrice(String symbol) {
            log("      StockService.getPrice: " + symbol);
            return 100;
        }

        @Override
        public int buy(String symbol, int quantity) {
            log("      StockService.buy: " + quantity + " x " + symbol);
            return quantity * 100;
        }
    }

    // ===== Around advice, the 2016 way. Inside Spring, every @Around becomes one of these =====
    static class TimerInterceptor implements MethodInterceptor {

        @Override
        public Object invoke(MethodInvocation mi) throws Throwable {
            log("  Timer start: " + mi.getMethod().getName());
            Object result = mi.proceed();   // the next interceptor, or the real method at the end
            log("  Timer end: returned " + result);
            return result;
        }
    }

    // ===== Before advice, the 2016 way. Spring wraps it in a MethodBeforeAdviceInterceptor =====
    static class AuditBeforeAdvice implements MethodBeforeAdvice {

        @Override
        public void before(Method method, Object[] args, Object target) {
            log("    Audit before: " + method.getName() + Arrays.toString(args));
        }
    }

    // ===== Static pointcut: decides from the method alone, so Spring checks it once and remembers =====
    static class GetPriceOnly extends StaticMethodMatcherPointcut {

        @Override
        public boolean matches(Method method, Class<?> targetClass) {
            return method.getName().equals("getPrice");
        }
    }

    // ===== Dynamic pointcut: decides from the argument values, so Spring checks it on every call =====
    static class BigOrderOnly extends DynamicMethodMatcherPointcut {

        @Override
        public boolean matches(Method method, Class<?> targetClass) {   // static part, checked first: only buy(..)
            return method.getName().equals("buy");
        }

        @Override
        public boolean matches(Method method, Class<?> targetClass, Object... args) {   // runs on every buy() call
            int quantity = (Integer) args[1];
            boolean big = quantity > 10;
            log("    dynamic check: quantity " + quantity + " > 10? " + big);
            return big;
        }
    }

    static List<String> names(List<?> items) {
        List<String> result = new ArrayList<>();
        for (Object item : items) {
            result.add(item.getClass().getSimpleName());
        }
        return result;
    }

    static List<String> chainFor(ProxyFactory factory, String methodName) throws NoSuchMethodException {
        Method method = methodName.equals("buy")
                ? PriceService.class.getMethod("buy", String.class, int.class)
                : PriceService.class.getMethod("getPrice", String.class);
        return names(factory.getInterceptorsAndDynamicInterceptionAdvice(method, StockService.class));
    }

    public static void main(String[] args) throws Exception {
        // ---------- A: build a proxy by hand. Order of addAdvice = order of the chain ----------
        ProxyFactory factory = new ProxyFactory(new StockService());   // the target implements an interface
        factory.addAdvice(new TimerInterceptor());                      // chain index 0
        factory.addAdvice(new AuditBeforeAdvice());                     // chain index 1
        PriceService proxy = (PriceService) factory.getProxy();

        log("A1 proxy.getPrice(TCS)");
        proxy.getPrice("TCS");

        List<String> advices = new ArrayList<>();
        for (Advisor advisor : ((Advised) proxy).getAdvisors()) {
            advices.add(advisor.getAdvice().getClass().getSimpleName());
        }
        log("A2 advices we added:     " + advices);
        log("A3 chain at call time:   " + chainFor(factory, "getPrice"));

        // ---------- B: JDK proxy (interface) vs CGLIB proxy (subclass) ----------
        log("B1 JDK proxy? " + AopUtils.isJdkDynamicProxy(proxy));
        log("B2 proxy is a PriceService? " + (proxy instanceof PriceService));
        log("B3 proxy is a StockService? " + (proxy instanceof StockService));

        ProxyFactory classFactory = new ProxyFactory(new StockService());
        classFactory.setProxyTargetClass(true);                         // force a subclass, like Spring Boot does
        classFactory.addAdvice(new TimerInterceptor());
        Object cglibProxy = classFactory.getProxy();
        log("B4 CGLIB proxy? " + AopUtils.isCglibProxy(cglibProxy));
        log("B5 CGLIB proxy is a StockService? " + (cglibProxy instanceof StockService));

        // ---------- C: static pointcut, only getPrice gets the timer ----------
        ProxyFactory staticFactory = new ProxyFactory(new StockService());
        staticFactory.addAdvisor(new DefaultPointcutAdvisor(new GetPriceOnly(), new TimerInterceptor()));
        PriceService staticProxy = (PriceService) staticFactory.getProxy();

        log("C1 getPrice(INFY)");
        staticProxy.getPrice("INFY");
        log("C2 buy(INFY, 5)");
        staticProxy.buy("INFY", 5);

        // ---------- D: dynamic pointcut, the timer only for big orders ----------
        ProxyFactory dynamicFactory = new ProxyFactory(new StockService());
        dynamicFactory.addAdvisor(new DefaultPointcutAdvisor(new BigOrderOnly(), new TimerInterceptor()));
        PriceService dynamicProxy = (PriceService) dynamicFactory.getProxy();

        log("D0 chain for buy:        " + chainFor(dynamicFactory, "buy"));
        log("D1 buy(TCS, 5)");
        dynamicProxy.buy("TCS", 5);
        log("D2 buy(TCS, 50)");
        dynamicProxy.buy("TCS", 50);
        log("D3 getPrice(TCS)");
        dynamicProxy.getPrice("TCS");
    }
}
