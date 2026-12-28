package com.interview.springannotations.lesson01;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.interview.springannotations.lesson01.AnnotationGapsDemo.Car;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.Checkout;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.ConsoleNotifier;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.Engine;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.FullConfig;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.Gateway;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.LiteConfig;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.Notifier;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.Razorpay;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.SmsNotifier;
import com.interview.springannotations.lesson01.AnnotationGapsDemo.Stripe;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.NoUniqueBeanDefinitionException;
import org.springframework.beans.factory.UnsatisfiedDependencyException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.stereotype.Component;

// Testing gym, Drill 8 (Level 2). Guide: revision/testing-gym.md, section "Drill 8".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=AnnotationGapsDemoPractice
// Answer key: AnnotationGapsDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
class AnnotationGapsDemoPractice {

    // My ZOMBIES list:
    // O:
    // I:
    // O (profiles):
    // Z:
    // E:

    // Tip: to build a broken setup on purpose, write a small @Component class inside this test class.

    @Test
    void deleteMeWhenYouStart() {
        fail("Write your list above, then one @Test per line. Delete this method.");
    }
}
