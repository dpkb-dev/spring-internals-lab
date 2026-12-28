package com.interview.springcore.lesson06;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.interview.springcore.lesson06.EventsDemo.EmailListener;
import com.interview.springcore.lesson06.EventsDemo.FraudListener;
import com.interview.springcore.lesson06.EventsDemo.InventoryListener;
import com.interview.springcore.lesson06.EventsDemo.OrderPlaced;
import com.interview.springcore.lesson06.EventsDemo.OrderService;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

// Testing gym, Drill 6 (Level 2). Guide: revision/testing-gym.md, section "Drill 6".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=EventsDemoPractice
// Answer key: EventsDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
class EventsDemoPractice {

    // My ZOMBIES list (the table in the guide has the scenarios):
    // Unit, no Spring:
    // O:
    // B:
    // E:
    // Z:

    // TODO: for the container tests: before each test clear EventsDemo.LOG and start a context with
    // OrderService and the 3 listeners; close it after each test.

    @Test
    void deleteMeWhenYouStart() {
        fail("Write your list above, then one @Test per line. Delete this method.");
    }
}
