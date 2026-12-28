package com.interview.springcore.lesson04;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.interview.springcore.lesson04.BeanScopeDemo.CheckoutRight;
import com.interview.springcore.lesson04.BeanScopeDemo.CheckoutWrong;
import com.interview.springcore.lesson04.BeanScopeDemo.Counter;
import com.interview.springcore.lesson04.BeanScopeDemo.ShoppingCart;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

// Scope tests need the real container (scope is a container rule), so no mocks here.
class BeanScopeDemoTest {

    private AnnotationConfigApplicationContext ctx;

    @BeforeEach
    void startContainer() {
        ctx = new AnnotationConfigApplicationContext(
                Counter.class, ShoppingCart.class, CheckoutWrong.class, CheckoutRight.class);
    }

    @AfterEach
    void closeContainer() {
        ctx.close();
    }

    @Test
    @DisplayName("Singleton: two getBean calls give the same object")
    void singletonIsSameObject() {
        assertSame(ctx.getBean(Counter.class), ctx.getBean(Counter.class));
    }

    @Test
    @DisplayName("Singleton: state is shared, so a field in a singleton is shared by every user")
    void singletonSharesState() {
        ctx.getBean(Counter.class).next();
        assertEquals(2, ctx.getBean(Counter.class).next());
    }

    @Test
    @DisplayName("Prototype: every getBean gives a new object")
    void prototypeIsNewObject() {
        assertNotSame(ctx.getBean(ShoppingCart.class), ctx.getBean(ShoppingCart.class));
    }

    @Test
    @DisplayName("Prototype: each object has its own state")
    void prototypeHasOwnState() {
        ShoppingCart a = ctx.getBean(ShoppingCart.class);
        ShoppingCart b = ctx.getBean(ShoppingCart.class);
        a.add("phone");
        assertEquals(List.of("phone"), a.items());
        assertTrue(b.items().isEmpty());
    }

    @Test
    @DisplayName("Startup: singleton is built eagerly, prototype is not built until asked")
    void singletonEagerPrototypeLazy() {
        assertTrue(ctx.getBeanFactory().containsSingleton("beanScopeDemo.Counter"));
        assertFalse(ctx.getBeanFactory().containsSingleton("beanScopeDemo.ShoppingCart"));
    }

    @Test
    @DisplayName("Trap: prototype inside a singleton is injected once, so everyone gets the same cart")
    void prototypeInsideSingletonIsCreatedOnce() {
        CheckoutWrong wrong = ctx.getBean(CheckoutWrong.class);
        assertSame(wrong.cart(), wrong.cart());
    }

    @Test
    @DisplayName("Fix: ObjectProvider gives a fresh cart on every call")
    void objectProviderGivesFreshCart() {
        CheckoutRight right = ctx.getBean(CheckoutRight.class);
        assertNotSame(right.cart(), right.cart());
    }

    @Test
    @DisplayName("Spring singleton = one per bean name in one container, NOT one per JVM (not GoF singleton)")
    void springSingletonIsPerBeanName() {
        try (AnnotationConfigApplicationContext two = new AnnotationConfigApplicationContext()) {
            two.registerBean("counterA", Counter.class);
            two.registerBean("counterB", Counter.class);
            two.refresh();
            assertNotSame(two.getBean("counterA"), two.getBean("counterB"));
        }
    }
}
