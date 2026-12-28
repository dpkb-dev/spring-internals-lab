package com.interview.springcore.lesson02.before;

// BEFORE (2016 style, Java 8 syntax): optional dependency; no bean of this type is declared in the XML.
public interface AuditLogger {

    void log(String msg);
}