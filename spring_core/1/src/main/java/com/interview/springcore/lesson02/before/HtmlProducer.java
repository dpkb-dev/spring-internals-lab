package com.interview.springcore.lesson02.before;

// BEFORE (2016 style, Java 8 syntax): one strategy. Declared in injection-beans.xml as id="htmlProducer".
public class HtmlProducer implements MessageProducer {

    public String produce(String msg) {
        return "<html>" + msg + "</html>";
    }
}