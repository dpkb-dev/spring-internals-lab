package com.interview.springannotations.lesson02;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;

import com.interview.springannotations.lesson02.ConfigPropertiesDemo.AppConfig;
import com.interview.springannotations.lesson02.ConfigPropertiesDemo.AutopayService;
import com.interview.springannotations.lesson02.ConfigPropertiesDemo.LimitChecker;
import com.interview.springannotations.lesson02.ConfigPropertiesDemo.PaymentProperties;
import com.interview.springannotations.lesson02.ConfigPropertiesDemo.TimeoutReader;
import jakarta.validation.constraints.Max;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.SystemEnvironmentPropertySource;

// Testing gym, Drill 9 (Level 2). Guide: revision/testing-gym.md, section "Drill 9".
// Steps: 1) write your ZOMBIES list in the comment below, 2) replace every fail(...) with a real test,
// 3) run from the project folder: mvn -o -q test -Dtest=ConfigPropertiesDemoPractice
// Answer key: ConfigPropertiesDemoTest.java. Open it only after you finish.
// The name ends in "Practice", not "Test", so the normal "mvn test" skips this file.
class ConfigPropertiesDemoPractice {

    // My ZOMBIES list:
    // O:
    // B:
    // Z:
    // flag (3 states):
    // unit, no Spring:

    // A small Spring context, no web server, starts in milliseconds. SpringApplication sets Boot's conversion service
    // (so @Value can turn "3s" into a Duration); ApplicationContextRunner does not, so we set it here.
    private static ApplicationContextRunner base() {
        return new ApplicationContextRunner()   // next line: lambda = ApplicationContextInitializer.initialize(ctx): called before refresh, so before any bean exists
                .withInitializer(ctx -> ctx.getBeanFactory().setConversionService(ApplicationConversionService.getSharedInstance()))
                .withUserConfiguration(AppConfig.class);
    }

    // The demo's good properties
    private final ApplicationContextRunner runner = base()
            .withPropertyValues(ConfigPropertiesDemo.GOOD)
            .withPropertyValues("payment.max-retries=3");

    // Given: a LimitChecker with the given daily limit, built with plain new (a record needs no Spring)
    private static LimitChecker checker(String limit) {
        PaymentProperties props = new PaymentProperties("https://x", Duration.ofSeconds(1), 3, new BigDecimal(limit),
                new PaymentProperties.Upi(false), Map.of());
        return new LimitChecker(props);
    }

    @Test
    void deleteMeWhenYouStart() {
        fail("Write your list above, then one @Test per line. Delete this method.");
    }
}
