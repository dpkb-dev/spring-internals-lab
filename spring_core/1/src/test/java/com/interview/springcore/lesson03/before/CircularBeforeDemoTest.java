package com.interview.springcore.lesson03.before;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.beans.factory.BeanCurrentlyInCreationException;
import org.springframework.context.support.ClassPathXmlApplicationContext;

// BEFORE-style tests (Java 8 syntax: no var): the book's two claims, checked on today's Spring.
// Compare with lesson03/CircularDependencyDemoTest.java (AFTER).
class CircularBeforeDemoTest {

    private static ClassPathXmlApplicationContext context(String xml, boolean allowCircular) {
        ClassPathXmlApplicationContext ctx = new ClassPathXmlApplicationContext(new String[] {xml}, false);
        ctx.setAllowCircularReferences(allowCircular);
        return ctx;
    }

    private static Throwable rootCause(Throwable t) {
        while (t.getCause() != null) t = t.getCause();
        return t;
    }

    @Test
    @DisplayName("Book claim 1 (true in 2016): setter cycle works when circular references are allowed")
    void setterCycleWorks() {
        try (ClassPathXmlApplicationContext ctx = context("lesson03/setter-cycle.xml", true)) {
            ctx.refresh();
            UserService user = ctx.getBean("userService", UserService.class);
            assertSame(user, user.account.user);          // the cycle closes on the same object
        }
    }

    @Test
    @DisplayName("Book claim 2 (still true): constructor cycle always fails")
    void constructorCycleFails() {
        try (ClassPathXmlApplicationContext ctx = context("lesson03/constructor-cycle.xml", true)) {
            BeanCreationException ex = assertThrows(BeanCreationException.class, ctx::refresh);   // ctx::refresh = () -> ctx.refresh() = Executable.execute(): assertThrows runs it and catches the exception
            assertInstanceOf(BeanCurrentlyInCreationException.class, rootCause(ex));
        }
    }

    @Test
    @DisplayName("What changed: with the Boot 2.6+ rule, even the setter cycle fails")
    void setterCycleFailsUnderBootRule() {
        try (ClassPathXmlApplicationContext ctx = context("lesson03/setter-cycle.xml", false)) {
            BeanCreationException ex = assertThrows(BeanCreationException.class, ctx::refresh);
            assertInstanceOf(BeanCurrentlyInCreationException.class, rootCause(ex));
        }
    }
}
