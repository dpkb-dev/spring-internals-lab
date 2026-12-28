package com.interview.springcore.lesson05;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.BeanNameAware;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

// Lesson 5: bean lifecycle. What Spring calls on a bean, and in which order, from "recipe" to "destroyed".
public class LifecycleDemo {

    static final List<String> EVENTS = new ArrayList<>();   // demo only: records the order of calls for the test

    static void log(String event) {
        EVENTS.add(event);
        System.out.println(EVENTS.size() + ". " + event);
    }

    // ===== The dependency =====
    @Component
    static class PaymentClient {
    }

    // ===== The bean we watch: it uses every lifecycle hook =====
    static class PaymentService implements BeanNameAware, InitializingBean, DisposableBean {
        private final PaymentClient client;

        PaymentService(PaymentClient client) {
            this.client = client;
            log("constructor (dependency injected)");
        }

        @Override
        public void setBeanName(String name) {
            log("Aware: my bean name is " + name);
        }

        @PostConstruct
        void postConstruct() {
            log("@PostConstruct");
        }

        @Override
        public void afterPropertiesSet() {
            log("InitializingBean.afterPropertiesSet");
        }

        void customInit() {
            log("@Bean(initMethod)");
        }

        void pay(int amount) {
            log("READY: pay " + amount);
        }

        @PreDestroy
        void preDestroy() {
            log("@PreDestroy");
        }

        @Override
        public void destroy() {
            log("DisposableBean.destroy");
        }

        void customDestroy() {
            log("@Bean(destroyMethod)");
        }
    }

    // ===== @Bean lets us name an init and a destroy method (XML: init-method, destroy-method) =====
    @Configuration
    static class AppConfig {

        @Bean(initMethod = "customInit", destroyMethod = "customDestroy")
        PaymentService paymentService(PaymentClient client) {
            return new PaymentService(client);
        }
    }

    // ===== BeanFactoryPostProcessor: runs ONCE, on the recipes, before any normal bean is built =====
    @Component
    static class RecipeEditor implements BeanFactoryPostProcessor {

        @Override
        public void postProcessBeanFactory(ConfigurableListableBeanFactory factory) {
            boolean built = factory.containsSingleton("paymentService");
            log("BeanFactoryPostProcessor: recipes ready, paymentService built yet? " + built);
        }
    }

    // ===== BeanPostProcessor: runs for EVERY bean, before and after its init methods =====
    @Component
    static class WatchPostProcessor implements BeanPostProcessor {

        @Override
        public Object postProcessBeforeInitialization(Object bean, String name) {
            if (bean instanceof PaymentService) {
                log("BeanPostProcessor BEFORE init");
            }
            return bean;
        }

        @Override
        public Object postProcessAfterInitialization(Object bean, String name) {
            if (bean instanceof PaymentService) {
                log("BeanPostProcessor AFTER init (AOP proxies are made here)");
            }
            return bean;                             // could return a wrapper (proxy) instead
        }
    }

    // ===== Prototype: init runs, but Spring never calls its destroy =====
    @Component
    @Scope("prototype")
    static class ReportJob {

        @PostConstruct
        void start() {
            log("ReportJob (prototype) @PostConstruct");
        }

        @PreDestroy
        void stop() {
            log("ReportJob (prototype) @PreDestroy");   // never printed
        }
    }

    public static void main(String[] args) {
        try (var ctx = new AnnotationConfigApplicationContext(   // var = AnnotationConfigApplicationContext
                AppConfig.class, PaymentClient.class, RecipeEditor.class, WatchPostProcessor.class, ReportJob.class)) {

            PaymentService service = ctx.getBean(PaymentService.class);
            service.pay(100);

            ctx.getBean(ReportJob.class);
            log("closing the container");
        }
    }
}
