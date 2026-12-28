package com.interview.springcore.lesson02;

import java.util.Map;
import java.util.Properties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

// The road from tight coupling to Spring IoC, using the book's MessageWriter example (pages 8-26).
// Each stage fixes one problem of the stage before it.
public class StrategyToIocDemo {

    // ===== Stage 1: concrete class, tight coupling =====
    static class HtmlProducerV1 {
        String produce(String msg) { return "<html>" + msg + "</html>"; }
    }

    static class WriterV1 {
        private final HtmlProducerV1 producer = new HtmlProducerV1(); // welded to HTML
        String write(String msg) {
            return producer.produce(msg); }
    }

    // ===== Stage 2: strategy = interface + composition (HAS-A) =====
    interface MessageProducer {                      // design to interface
        String produce(String msg);
    }

    static class HtmlProducer implements MessageProducer {
        public String produce(String msg) { return "<html>" + msg + "</html>"; }
    }

    static class PdfProducer implements MessageProducer {
        public String produce(String msg) { return "%PDF " + msg; }
    }

    static class WriterV2 {
        private final MessageProducer producer = new HtmlProducer(); // still `new` of a concrete class
        String write(String msg) { return producer.produce(msg); }
    }

    // ===== Stage 3: factory = dependency pull with a logical name =====
    static class ProducerFactory {
        static MessageProducer create(String type) {
            return switch (type) {
                case "html" -> new HtmlProducer();
                case "pdf" -> new PdfProducer();
                default -> throw new IllegalArgumentException(type);
            };
        }
    }

    static class WriterV3 {
        private final MessageProducer producer = ProducerFactory.create("html"); // "html" is still hard-coded
        String write(String msg) { return producer.produce(msg); }
    }

    // ===== Stage 4: injection = someone outside hands the object in =====
    static class Writer {
        private final MessageProducer producer;
        Writer(MessageProducer producer) { this.producer = producer; } // no new, no factory
        String write(String msg) { return producer.produce(msg); }
    }

    // ===== Stage 5: config file + reflection = zero code change to switch =====
    static MessageProducer fromConfig(Properties props) throws Exception {
        String className = props.getProperty("producer.class");
        return (MessageProducer) Class.forName(className).getDeclaredConstructor().newInstance();
    }

    // ===== Stage 6: Spring does stages 4 + 5 for you (modern Boot style) =====
    @Component("html")
    static class HtmlBean extends HtmlProducer { }

    @Component("pdf")
    static class PdfBean extends PdfProducer { }

    @Service
    static class SpringWriter {
        private final MessageProducer producer;

        // Spring injects ALL MessageProducer beans as a map: bean name -> bean.
        SpringWriter(Map<String, MessageProducer> producers,
                     @Value("${message.type:html}") String type) {
            this.producer = producers.get(type);
        }

        String write(String msg) { return producer.produce(msg); }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("1 concrete : " + new WriterV1().write("hi"));
        System.out.println("2 strategy : " + new WriterV2().write("hi"));
        System.out.println("3 factory  : " + new WriterV3().write("hi"));
        System.out.println("4 inject   : " + new Writer(new PdfProducer()).write("hi"));

        Properties props = new Properties();
        props.setProperty("producer.class", PdfProducer.class.getName()); // imagine this line lives in app.properties
        System.out.println("5 config   : " + new Writer(fromConfig(props)).write("hi"));

        System.setProperty("message.type", "pdf");                         // in Boot: message.type=pdf in application.yml
        try (var ctx = new AnnotationConfigApplicationContext(HtmlBean.class, PdfBean.class, SpringWriter.class)) {   // var = AnnotationConfigApplicationContext
            System.out.println("6 spring   : " + ctx.getBean(SpringWriter.class).write("hi"));
        }
    }
}
