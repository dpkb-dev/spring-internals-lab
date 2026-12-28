package com.interview.springannotations.lesson02;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.stereotype.Component;
import org.springframework.validation.FieldError;
import org.springframework.validation.annotation.Validated;

// Spring annotations, lesson 2: reading configuration in a bank's payment service.
// Part A: @Value. Part B: @ConfigurationProperties (types, nesting, env variables). Part C: @Validated. Part D: @ConditionalOnProperty.
public class ConfigPropertiesDemo {

    // ===================== Part A: @Value, one key at a time =====================
    @Component
    static class TimeoutReader {
        private final Duration timeout;
        private final int pageSize;

        TimeoutReader(@Value("${payment.timeout}") Duration timeout,          // no default: a missing key stops the app
                      @Value("${payment.page-size:30}") int pageSize) {        // default after ':' hides a missing key
            this.timeout = timeout;
            this.pageSize = pageSize;
        }

        Duration timeout() {
            return timeout;
        }

        int pageSize() {
            return pageSize;
        }
    }

    // ===================== Part B + C: one typed, validated object for the whole "payment" group =====================
    @Validated                                       // run the jakarta.validation checks below once, at startup
    @ConfigurationProperties(prefix = "payment")
    record PaymentProperties(
            @NotBlank String gatewayUrl,             // payment.gateway-url, payment.gatewayUrl or PAYMENT_GATEWAYURL
            Duration timeout,                        // "3s" -> PT3S
            @Min(1) @Max(5) int maxRetries,          // a bad value fails the startup, not a payment at 2 AM
            @Positive BigDecimal dailyLimit,         // "50000" -> BigDecimal
            @Valid Upi upi,                          // nested group: payment.upi.*
            Map<String, String> bankCodes) {         // payment.bank-codes.hdfc=HDFC0001 -> {hdfc=HDFC0001}

        record Upi(boolean autopayEnabled) {
        }
    }

    // A class that uses the settings. It takes the record in its constructor, so a unit test needs no Spring at all.
    @Component
    static class LimitChecker {
        private final PaymentProperties props;

        LimitChecker(PaymentProperties props) {
            this.props = props;
        }

        boolean allowed(BigDecimal amount) {
            return amount.compareTo(props.dailyLimit()) <= 0;
        }
    }

    // ===================== Part D: a feature flag. The bean exists only when the property says "true" =====================
    @Component
    @ConditionalOnProperty(prefix = "payment.upi", name = "autopay-enabled", havingValue = "true")
    static class AutopayService {
    }

    @Configuration
    @EnableConfigurationProperties(PaymentProperties.class)   // a record is not a @Component: register it here
    @Import({TimeoutReader.class, LimitChecker.class, AutopayService.class})
    @ImportAutoConfiguration(PropertyPlaceholderAutoConfiguration.class)   // like every Boot app: a missing ${key} is an error, not left as text
    static class AppConfig {
    }

    static final String[] GOOD = {
        "payment.gateway-url=https://pay.bank.test",
        "payment.timeout=3s",
        "payment.daily-limit=50000",
        "payment.upi.autopay-enabled=true",
        "payment.bank-codes.hdfc=HDFC0001",
        "payment.bank-codes.sbi=SBIN0001"
    };

    // Starts a small Spring Boot app (no web server) with these properties and these "environment variables".
    static ConfigurableApplicationContext start(Map<String, Object> envVars, String... properties) {
        return new SpringApplicationBuilder(AppConfig.class)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .logStartupInfo(false)
                .properties("logging.level.root=off")
                .properties(properties)
                .initializers(ctx -> ctx.getEnvironment().getPropertySources()   // lambda = ApplicationContextInitializer.initialize(ctx): called before refresh, so before any bean exists
                        .addFirst(new SystemEnvironmentPropertySource("demo-systemEnvironment", envVars)))   // Boot applies the env-var name rules only to a source named "systemEnvironment" or "...-systemEnvironment"
                .run();
    }

    static void log(String line) {
        System.out.println(line);
    }

    public static void main(String[] args) {
        Map<String, Object> env = Map.of("PAYMENT_MAXRETRIES", "4");   // like "export PAYMENT_MAXRETRIES=4" on the server

        boolean autopayOn;
        try (var ctx = start(env, GOOD)) {   // var = ConfigurableApplicationContext
            TimeoutReader reader = ctx.getBean(TimeoutReader.class);
            log("A1 @Value payment.timeout: " + reader.timeout());
            log("A2 @Value payment.page-size (missing, default): " + reader.pageSize());

            PaymentProperties props = ctx.getBean(PaymentProperties.class);
            log("B1 timeout " + props.timeout() + ", daily limit " + props.dailyLimit() + ", upi " + props.upi());
            log("B2 maxRetries from env var PAYMENT_MAXRETRIES: " + props.maxRetries());
            log("B3 bank codes map: " + new TreeMap<>(props.bankCodes()));
            log("B4 limit check 70000 allowed? " + ctx.getBean(LimitChecker.class).allowed(new BigDecimal("70000")));
            autopayOn = !ctx.getBeansOfType(AutopayService.class).isEmpty();
        }

        try (var ctx = start(Map.of("PAYMENT_MAXRETRIES", "9"), GOOD)) {   // var = ConfigurableApplicationContext
            log("C1 never printed: the app must not start");
        } catch (RuntimeException e) {
            log("C1 maxRetries=9 -> app did not start: " + firstValidationMessage(e));
        }

        log("D1 autopay flag true  -> AutopayService bean? " + autopayOn);
        String[] flagOff = GOOD.clone();
        flagOff[3] = "payment.upi.autopay-enabled=false";
        try (var ctx = start(env, flagOff)) {   // var = ConfigurableApplicationContext
            log("D2 autopay flag false -> AutopayService bean? " + !ctx.getBeansOfType(AutopayService.class).isEmpty());
        }
    }

    // Walks the cause chain to the validation error, e.g. "maxRetries must be less than or equal to 5".
    static String firstValidationMessage(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof BindValidationException bve) {
                FieldError error = (FieldError) bve.getValidationErrors().getAllErrors().get(0);
                return error.getField() + " " + error.getDefaultMessage();
            }
        }
        return "no validation error found: " + e;
    }
}
