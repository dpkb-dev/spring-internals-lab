package com.interview.springcore.lesson05;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.fail;

import com.interview.springcore.lesson05.LifecycleDemo.AppConfig;
import com.interview.springcore.lesson05.LifecycleDemo.PaymentClient;
import com.interview.springcore.lesson05.LifecycleDemo.PaymentService;
import com.interview.springcore.lesson05.LifecycleDemo.RecipeEditor;
import com.interview.springcore.lesson05.LifecycleDemo.ReportJob;
import com.interview.springcore.lesson05.LifecycleDemo.WatchPostProcessor;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

// Testing gym, Drill 5 (Level 2). Guide: revision/testing-gym.md, section "Drill 5".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=LifecycleDemoPractice
// Answer key: LifecycleDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
class LifecycleDemoPractice {

    // My ZOMBIES list:
    //

    // TODO: LifecycleDemo.EVENTS is shared by every test. What must happen before each test?

    // Given: starts the container with every class of the lesson
    private AnnotationConfigApplicationContext start() {
        return new AnnotationConfigApplicationContext(
                AppConfig.class, PaymentClient.class, RecipeEditor.class, WatchPostProcessor.class, ReportJob.class);
    }

    @Test
    @DisplayName("O / startup: the 8 hooks run in the right order")
    void startupOrder() {
        fail("Write this test");
    }

    @Test
    @DisplayName("Z / no container: plain new runs only the constructor")
    void plainNewSkipsLifecycle() {
        fail("Write this test");
    }

    @Test
    @DisplayName("I / destroy hooks run only on close(), in the right order")
    void destroyOrderOnClose() {
        fail("Write this test");
    }

    @Test
    @DisplayName("M / prototype: 2 getBean calls give 2 inits and no destroy")
    void prototypeIsNeverDestroyed() {
        fail("Write this test");
    }
}
