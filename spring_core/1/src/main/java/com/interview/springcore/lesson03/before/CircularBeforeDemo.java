package com.interview.springcore.lesson03.before;

import org.springframework.context.support.ClassPathXmlApplicationContext;

// BEFORE (2016 style, Java 8 syntax: no var): the four classes are in their own files in this package,
// the cycles are wired in src/main/resources/lesson03/setter-cycle.xml and constructor-cycle.xml.
// Compare with lesson03/CircularDependencyDemo.java (AFTER: annotations + Boot 2.6+ default).
// Note: Spring 6 itself needs Java 17 to run; only the code style here is Java 8.
public class CircularBeforeDemo {

    static void load(String title, String xml, boolean allowCircular) {
        // Build the context without refreshing, so we can set the flag first (true = 2016 / plain Spring default).
        try (ClassPathXmlApplicationContext ctx = new ClassPathXmlApplicationContext(new String[] {xml}, false)) {
            ctx.setAllowCircularReferences(allowCircular);
            ctx.refresh();
            UserService user = ctx.getBean("userService", UserService.class);
            System.out.println("OK    " + title + " -> user.account.user == user ? " + (user.account.user == user));
        } catch (Exception e) {
            Throwable root = e;
            while (root.getCause() != null) {
                root = root.getCause();
            }
            System.out.println("FAIL  " + title + " -> " + root.getClass().getSimpleName());
        }
    }

    public static void main(String[] args) {
        load("1. setter cycle, 2016 default (circular allowed)", "lesson03/setter-cycle.xml", true);
        load("2. constructor cycle, 2016 default", "lesson03/constructor-cycle.xml", true);
        load("3. setter cycle, Boot 2.6+ rule (circular NOT allowed)", "lesson03/setter-cycle.xml", false);
    }
}