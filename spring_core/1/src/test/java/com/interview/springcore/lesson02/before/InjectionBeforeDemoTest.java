package com.interview.springcore.lesson02.before;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoUniqueBeanDefinitionException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

// BEFORE-style tests (Java 8 syntax: no var): everything checked through the XML context.
// Compare with lesson02/InjectionDemoTest.java (AFTER: plain new + mocks, plus one wiring test).
@SpringJUnitConfig(locations = "classpath:lesson02/injection-beans.xml")
class InjectionBeforeDemoTest {

    @Autowired
    ApplicationContext ctx;

    @Test
    @DisplayName("Strategy: XML ref=pdfProducer decides the output, Java untouched")
    void xmlPicksStrategy() {
        assertEquals("%PDF hi", ctx.getBean("messageWriter", MessageWriter.class).write("hi"));
    }

    @Test
    @DisplayName("constructor-arg refs choose the beans; optional property left out -> audit=false")
    void constructorArgsAndOptionalProperty() {
        assertEquals("razorpay 100 | stripe 100 | audit=false",
                ctx.getBean("checkoutService", CheckoutService.class).checkout(100));
    }

    @Test
    @DisplayName("Two beans of one type, asked by type -> NoUniqueBeanDefinitionException")
    void byTypeIsAmbiguous() {
        assertThrows(NoUniqueBeanDefinitionException.class,
                () -> ctx.getBean(PaymentGateway.class));   // lambda = Executable.execute(): assertThrows runs it and catches the exception
    }
}
