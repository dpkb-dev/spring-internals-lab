package com.interview.springcore.lesson02.before;

// BEFORE (2016 style, Java 8 syntax): another strategy. Declared in injection-beans.xml as id="pdfProducer".
public class PdfProducer implements MessageProducer {

    public String produce(String msg) {
        return "%PDF " + msg;
    }
}