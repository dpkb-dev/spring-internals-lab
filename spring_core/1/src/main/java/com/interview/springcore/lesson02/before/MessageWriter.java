package com.interview.springcore.lesson02.before;

// BEFORE (2016 style, Java 8 syntax): depends on the interface; XML <property name="producer" ref="..."/> picks the strategy.
public class MessageWriter {

    private MessageProducer producer;

    public void setProducer(MessageProducer producer) {
        this.producer = producer;
    }

    public String write(String msg) {
        return producer.produce(msg);
    }
}

