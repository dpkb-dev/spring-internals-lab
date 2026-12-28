package com.interview.springcore.lesson01.before;

import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.xml.XmlBeanDefinitionReader;
import org.springframework.context.support.ClassPathXmlApplicationContext;
import org.springframework.core.io.ClassPathResource;

// BEFORE (2016 style, Java 8 syntax: no var): PaymentClient and OrderService are plain classes in their own files,
// wiring is in src/main/resources/lesson01/ioc-beans.xml. Compare with lesson01/IocDemo.java (AFTER: annotations).
// Note: Spring 6 itself needs Java 17 to run; only the code style here is Java 8.
public class IocBeforeDemo {

    public static void main(String[] args) {
        // ---- Way 1: BeanFactory, exactly the book's flow (pages 28-30) ----
        // Book: new XmlBeanFactory(new ClassPathResource("...")). XmlBeanFactory was removed in Spring 6;
        // these two lines are its exact replacement.
        DefaultListableBeanFactory factory = new DefaultListableBeanFactory();              // empty IOC container
        new XmlBeanDefinitionReader(factory).loadBeanDefinitions(
                new ClassPathResource("lesson01/ioc-beans.xml"));                          // XML -> METADATA

        System.out.println("1. METADATA (bean definitions): " + String.join(", ", factory.getBeanDefinitionNames()));
        System.out.println("2. Objects in MAP before getBean: " + factory.getSingletonCount() + "  (BeanFactory is lazy)");

        OrderService first = factory.getBean("orderService", OrderService.class);          // reflection: create + setter
        System.out.println("3. Objects in MAP after getBean : " + factory.getSingletonCount() + "  -> " + first.placeOrder(500));

        OrderService second = factory.getBean("orderService", OrderService.class);         // served from the MAP
        System.out.println("4. Second getBean, same object? " + (first == second) + "  (singleton: read from MAP)");

        // ---- Way 2: ApplicationContext from XML: same XML, but creates singletons at startup ----
        try (ClassPathXmlApplicationContext ctx = new ClassPathXmlApplicationContext("lesson01/ioc-beans.xml")) {
            System.out.println("5. ApplicationContext, orderService created at startup (before any getBean)? "
                    + ctx.getBeanFactory().containsSingleton("orderService") + "  (ApplicationContext is eager)");
        }
    }
}
