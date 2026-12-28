package com.interview.springannotations.lesson02;

import static org.assertj.core.api.Assertions.assertThat;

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

class ConfigPropertiesDemoTest {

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

    private static ApplicationContextRunner withEnv(ApplicationContextRunner runner, String name, String value) {
        return runner.withInitializer(ctx -> ctx.getEnvironment().getPropertySources()
                .addFirst(new SystemEnvironmentPropertySource("test-systemEnvironment", Map.of(name, value))));
    }

    // ---------- Part A: @Value ----------

    @Test
    @DisplayName("@Value reads one key and converts \"3s\" to a Duration")
    void valueReadsTheKey() {   // next line: lambda = ContextConsumer.accept(ctx): run() starts the context, then calls it
        runner.run(ctx -> assertThat(ctx.getBean(TimeoutReader.class).timeout()).isEqualTo(Duration.ofSeconds(3)));
    }

    @Test
    @DisplayName("@Value with a default: a missing key silently gives the default")
    void valueDefaultHidesAMissingKey() {
        runner.run(ctx -> assertThat(ctx.getBean(TimeoutReader.class).pageSize()).isEqualTo(30));
    }

    @Test
    @DisplayName("@Value without a default: a missing key stops the app at startup")
    void valueWithoutDefaultStopsTheApp() {
        base()
                .withPropertyValues("payment.gateway-url=https://pay.bank.test", "payment.max-retries=3", "payment.daily-limit=1")
                .run(ctx -> {
                    assertThat(ctx).hasFailed();
                    assertThat(ctx.getStartupFailure()).rootCause().hasMessageContaining("Could not resolve placeholder 'payment.timeout'");
                });
    }

    // ---------- Part B: @ConfigurationProperties ----------

    @Test
    @DisplayName("Strings become types: Duration, BigDecimal, nested record, Map")
    void stringsBecomeTypes() {
        runner.run(ctx -> {
            PaymentProperties props = ctx.getBean(PaymentProperties.class);
            assertThat(props.timeout()).isEqualTo(Duration.ofSeconds(3));
            assertThat(props.dailyLimit()).isEqualByComparingTo("50000");
            assertThat(props.upi().autopayEnabled()).isTrue();
            assertThat(props.bankCodes()).containsEntry("hdfc", "HDFC0001").containsEntry("sbi", "SBIN0001");
        });
    }

    @Test
    @DisplayName("Relaxed binding: payment.gatewayUrl (camelCase) binds like payment.gateway-url")
    void camelCaseKeyAlsoBinds() {
        base().withPropertyValues("payment.gatewayUrl=https://camel.bank.test", "payment.timeout=3s",
                        "payment.max-retries=3", "payment.daily-limit=1")
                .run(ctx -> assertThat(ctx.getBean(PaymentProperties.class).gatewayUrl()).isEqualTo("https://camel.bank.test"));
    }

    @Test
    @DisplayName("Env var: dots become _, the dash is dropped: PAYMENT_MAXRETRIES -> payment.max-retries")
    void envVarDropsTheDash() {
        withEnv(runner, "PAYMENT_MAXRETRIES", "4")
                .run(ctx -> assertThat(ctx.getBean(PaymentProperties.class).maxRetries()).isEqualTo(4));
    }

    @Test
    @DisplayName("Env var, older form: the dash as _ also works: PAYMENT_MAX_RETRIES -> payment.max-retries")
    void envVarWithUnderscoreForTheDashAlsoBinds() {
        withEnv(runner, "PAYMENT_MAX_RETRIES", "4")
                .run(ctx -> assertThat(ctx.getBean(PaymentProperties.class).maxRetries()).isEqualTo(4));
    }

    // ---------- Part C: @Validated ----------

    @Test
    @DisplayName("Boundary: maxRetries = 5 is allowed")
    void fiveRetriesStarts() {
        runner.withPropertyValues("payment.max-retries=5").run(ctx -> assertThat(ctx).hasNotFailed());
    }

    @Test
    @DisplayName("Boundary: maxRetries = 6 stops the app at startup")
    void sixRetriesFailsAtStartup() {
        runner.withPropertyValues("payment.max-retries=6").run(ctx -> {
            assertThat(ctx).hasFailed();
            assertThat(ConfigPropertiesDemo.firstValidationMessage(ctx.getStartupFailure()))
                    .isEqualTo("maxRetries must be less than or equal to 5");
        });
    }

    @Test
    @DisplayName("Zero: a blank gateway URL stops the app (@NotBlank)")
    void blankUrlFailsAtStartup() {
        runner.withPropertyValues("payment.gateway-url=").run(ctx -> {
            assertThat(ctx).hasFailed();
            assertThat(ConfigPropertiesDemo.firstValidationMessage(ctx.getStartupFailure())).isEqualTo("gatewayUrl must not be blank");
        });
    }

    // Same constraint as PaymentProperties, but no @Validated on purpose
    @ConfigurationProperties(prefix = "unchecked")
    record UncheckedProps(@Max(5) int maxRetries) {
    }

    @Configuration
    @EnableConfigurationProperties(UncheckedProps.class)
    static class UncheckedConfig {
    }

    @Test
    @DisplayName("Without @Validated the @Max(5) is only decoration: 9 is accepted")
    void constraintsNeedValidated() {
        new ApplicationContextRunner()
                .withUserConfiguration(UncheckedConfig.class)
                .withPropertyValues("unchecked.max-retries=9")
                .run(ctx -> assertThat(ctx.getBean(UncheckedProps.class).maxRetries()).isEqualTo(9));
    }

    // ---------- Part D: @ConditionalOnProperty ----------

    @Test
    @DisplayName("Flag true: the AutopayService bean exists")
    void flagTrueCreatesTheBean() {
        runner.run(ctx -> assertThat(ctx).hasSingleBean(AutopayService.class));
    }

    @Test
    @DisplayName("Flag false: no AutopayService bean")
    void flagFalseNoBean() {
        runner.withPropertyValues("payment.upi.autopay-enabled=false").run(ctx -> assertThat(ctx).doesNotHaveBean(AutopayService.class));
    }

    @Test
    @DisplayName("Flag missing: no bean either (matchIfMissing is false by default)")
    void flagMissingNoBean() {
        base()
                .withPropertyValues("payment.gateway-url=https://pay.bank.test", "payment.timeout=3s",
                        "payment.max-retries=3", "payment.daily-limit=1")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(AutopayService.class));
    }

    // ---------- Plain unit test: a record needs no Spring ----------

    private static LimitChecker checker(String limit) {
        PaymentProperties props = new PaymentProperties("https://x", Duration.ofSeconds(1), 3, new BigDecimal(limit),
                new PaymentProperties.Upi(false), Map.of());
        return new LimitChecker(props);
    }

    @Test
    @DisplayName("Boundary: an amount equal to the daily limit is allowed, one rupee more is not")
    void limitBoundary() {
        LimitChecker checker = checker("50000");
        assertThat(checker.allowed(new BigDecimal("50000"))).isTrue();
        assertThat(checker.allowed(new BigDecimal("50001"))).isFalse();
    }

    @Test
    @DisplayName("Zero: a zero amount is allowed")
    void zeroAmountAllowed() {
        assertThat(checker("50000").allowed(BigDecimal.ZERO)).isTrue();
    }
}
