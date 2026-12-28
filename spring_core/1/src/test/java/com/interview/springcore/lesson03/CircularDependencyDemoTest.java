package com.interview.springcore.lesson03;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.beans.factory.BeanCurrentlyInCreationException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

// Lesson 3 tests: how to assert that a Spring context fails to start, and why.
class CircularDependencyDemoTest {

    private static AnnotationConfigApplicationContext context(boolean allowCircular, Class<?>... classes) {
        var ctx = new AnnotationConfigApplicationContext();   // var = AnnotationConfigApplicationContext
        ctx.setAllowCircularReferences(allowCircular);
        ctx.register(classes);
        return ctx;
    }

    private static Throwable rootCause(Throwable t) {
        while (t.getCause() != null) t = t.getCause();
        return t;
    }

    @Test
    @DisplayName("Constructor cycle fails even when circular references are allowed")
    void constructorCycleFails() {
        var ctx = context(true, CircularDependencyDemo.OrderService.class, CircularDependencyDemo.InvoiceService.class);   // var = AnnotationConfigApplicationContext
        // ctx::refresh = () -> ctx.refresh() = Executable.execute(): assertThrows runs it and catches the exception
        var ex = assertThrows(BeanCreationException.class, ctx::refresh);   // var = BeanCreationException
        assertInstanceOf(BeanCurrentlyInCreationException.class, rootCause(ex));
    }

    @Test
    @DisplayName("Field cycle fails with the Spring Boot 2.6+ default (circular not allowed)")
    void fieldCycleFailsLikeBoot() {
        var ctx = context(false, CircularDependencyDemo.UserService.class, CircularDependencyDemo.AccountService.class);   // var = AnnotationConfigApplicationContext

        var ex = assertThrows(BeanCreationException.class, ctx::refresh);   // var = BeanCreationException
        assertInstanceOf(BeanCurrentlyInCreationException.class, rootCause(ex));
    }

    @Test
    @DisplayName("@Lazy breaks a constructor cycle: the injected object is a CGLIB proxy")
    void lazyBreaksCycle() {
        var ctx = context(false, CircularDependencyDemo.CartService.class, CircularDependencyDemo.PriceService.class);   // var = AnnotationConfigApplicationContext

        assertDoesNotThrow(ctx::refresh);
        assertTrue(ctx.getBean(CircularDependencyDemo.CartService.class).priceClass().contains("SpringCGLIB"));
        ctx.close();
    }
}
