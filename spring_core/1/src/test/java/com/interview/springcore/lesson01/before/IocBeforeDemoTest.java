package com.interview.springcore.lesson01.before;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.xml.XmlBeanDefinitionReader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

// BEFORE-style tests (Java 8 syntax: no var): XML wiring + setter. Compare with lesson01/IocDemoTest.java (AFTER).
// 2016 used JUnit 4: @RunWith(SpringJUnit4ClassRunner.class) + @ContextConfiguration(locations = "...xml").
// Here the same idea runs on JUnit 5: @SpringJUnitConfig(locations = "...xml").
@SpringJUnitConfig(locations = "classpath:lesson01/ioc-beans.xml")
class IocBeforeDemoTest {

    @Autowired
    OrderService orderService;       // injected from the XML context

    @Test
    @DisplayName("XML wiring: <property> injected the real PaymentClient")
    void xmlWiresOrderService() {
        assertEquals("charged 500", orderService.placeOrder(500));
    }

    @Test
    @DisplayName("Unit with setter: works, but only if you remember to call the setter")
    void unitTestWithSetter() {
        PaymentClient client = mock(PaymentClient.class);
        when(client.charge(500)).thenReturn("ok-500");

        OrderService service = new OrderService();
        service.setClient(client);                   // forget this line -> NullPointerException

        assertEquals("ok-500", service.placeOrder(500));
    }

    @Test
    @DisplayName("Setter trap: object exists without its dependency -> NullPointerException")
    void forgottenSetter() {
        OrderService service = new OrderService();   // compiles fine, client is null
        assertThrows(NullPointerException.class, () -> service.placeOrder(500));   // lambda = Executable.execute(): assertThrows runs it and catches the exception
    }

    @Test
    @DisplayName("Book internals: BeanFactory is lazy, then serves the same object from its map")
    void beanFactoryLazyThenCached() {
        DefaultListableBeanFactory factory = new DefaultListableBeanFactory();
        new XmlBeanDefinitionReader(factory).loadBeanDefinitions(new ClassPathResource("lesson01/ioc-beans.xml"));

        assertEquals(0, factory.getSingletonCount());                   // only METADATA so far
        Object first = factory.getBean("orderService");
        assertEquals(2, factory.getSingletonCount());                   // orderService + paymentClient
        assertSame(first, factory.getBean("orderService"));             // read from the MAP
    }
}
