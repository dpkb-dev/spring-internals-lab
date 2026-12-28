package com.interview.springcore.lesson02.before;

// BEFORE (2016 style, Java 8 syntax): the strategy interface.
public interface MessageProducer {

    String produce(String msg);
}