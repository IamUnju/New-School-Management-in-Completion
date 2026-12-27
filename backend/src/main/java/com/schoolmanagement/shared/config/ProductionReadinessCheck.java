package com.schoolmanagement.shared.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Refuses to run the {@code prod} profile with settings that are only safe on a developer's machine: a fake payment
 * gateway would mark "pay now" requests as paid, development secrets would let anyone mint tokens or sign webhooks,
 * logged sign-in codes would let log readers take over parent accounts. Weaker settings (console SMS, local storage,
 * open API docs) are logged as warnings. The check runs once the context has started and stops the application on
 * any error.
 */
@Component
@Profile("prod")
public class ProductionReadinessCheck {

    private static final Logger log = LoggerFactory.getLogger(ProductionReadinessCheck.class);
    private static final List<String> WEAK_MARKERS = List.of("dev-only", "test-only", "change-me", "changeme", "secret", "password");

    public enum Severity {
        ERROR,
        WARNING
    }

    public record Finding(Severity severity, String setting, String message) {
    }

    private final Environment environment;

    public ProductionReadinessCheck(Environment environment) {
        this.environment = environment;
    }

    @EventListener(ApplicationStartedEvent.class)
    public void verify() {
        List<Finding> findings = evaluate(key -> environment.getProperty(key));
        findings.stream().filter(f -> f.severity() == Severity.WARNING)
                .forEach(f -> log.warn("Production check: {} — {}", f.setting(), f.message()));
        List<Finding> errors = findings.stream().filter(f -> f.severity() == Severity.ERROR).toList();
        if (!errors.isEmpty()) {
            errors.forEach(f -> log.error("Production check: {} — {}", f.setting(), f.message()));
            throw new IllegalStateException("Unsafe production configuration (" + errors.size()
                    + " problem(s), see the log above). Fix the environment variables and start again.");
        }
        log.info("Production check passed ({} warning(s))", findings.size());
    }

    /** Pure rule set over the configuration (a property lookup), so it can be tested without starting Spring. */
    public static List<Finding> evaluate(Function<String, String> config) {
        List<Finding> out = new ArrayList<>();
        String jwt = value(config, "app.security.jwt.secret");
        if (jwt.length() < 32 || weak(jwt)) {
            out.add(new Finding(Severity.ERROR, "JWT_SECRET",
                    "use a random secret of at least 32 characters (openssl rand -base64 48), not a development value"));
        }

        String origins = value(config, "app.security.cors.allowed-origins");
        if (origins.isBlank()) {
            out.add(new Finding(Severity.ERROR, "CORS_ALLOWED_ORIGINS", "set the HTTPS address of the web app"));
        }
        for (String origin : Arrays.stream(origins.split(",")).map(String::trim).filter(o -> !o.isEmpty()).toList()) {
            if (origin.contains("*")) {
                out.add(new Finding(Severity.ERROR, "CORS_ALLOWED_ORIGINS", "wildcards are not allowed: " + origin));
            } else if (!origin.startsWith("https://")) {
                out.add(new Finding(Severity.ERROR, "CORS_ALLOWED_ORIGINS", "only https:// origins are allowed: " + origin));
            }
        }

        String gateway = value(config, "app.finance.gateway.provider").toUpperCase(Locale.ROOT);
        if (gateway.isEmpty() || "FAKE".equals(gateway)) {
            out.add(new Finding(Severity.ERROR, "PAYMENT_GATEWAY_PROVIDER",
                    "the FAKE gateway confirms every mobile-money request at once; use AGGREGATOR"));
        } else {
            String webhook = value(config, "app.finance.gateway.webhook-secret");
            if (webhook.length() < 32 || weak(webhook)) {
                out.add(new Finding(Severity.ERROR, "PAYMENT_WEBHOOK_SECRET",
                        "use the provider's signing secret (at least 32 characters) so forged callbacks are refused"));
            }
            if (value(config, "app.finance.gateway.base-url").isBlank()) {
                out.add(new Finding(Severity.ERROR, "PAYMENT_GATEWAY_BASE_URL", "set the payment aggregator's API address"));
            }
        }

        if (bool(config, "app.identity.otp.log-codes")) {
            out.add(new Finding(Severity.ERROR, "app.identity.otp.log-codes", "sign-in codes must never be written to the log"));
        }
        if (bool(config, "app.communications.sms.log-content")) {
            out.add(new Finding(Severity.ERROR, "SMS_LOG_CONTENT", "SMS text (it can contain sign-in codes) must not be logged"));
        }

        String dbPassword = value(config, "spring.datasource.password");
        if (dbPassword.length() < 12 || weak(dbPassword) || "school".equals(dbPassword)) {
            out.add(new Finding(Severity.ERROR, "DB_PASSWORD", "use a strong database password (at least 12 characters)"));
        }
        if (value(config, "spring.data.redis.password").isBlank()) {
            out.add(new Finding(Severity.ERROR, "REDIS_PASSWORD", "Redis holds sign-in codes and sessions; protect it with a password"));
        }

        if ("console".equalsIgnoreCase(value(config, "app.communications.sms.provider"))) {
            out.add(new Finding(Severity.WARNING, "SMS_PROVIDER", "console: no SMS reaches parents (use beem or africastalking)"));
        }
        if ("local".equalsIgnoreCase(value(config, "app.storage.provider"))) {
            out.add(new Finding(Severity.WARNING, "STORAGE_PROVIDER", "local disk: back up the storage volume, or use minio"));
        }
        if (bool(config, "springdoc.api-docs.enabled") || bool(config, "springdoc.swagger-ui.enabled")) {
            out.add(new Finding(Severity.WARNING, "SWAGGER_ENABLED", "the API documentation is public"));
        }
        if (!value(config, "app.identity.bootstrap.super-admin-password").isBlank()) {
            out.add(new Finding(Severity.WARNING, "BOOTSTRAP_SUPERADMIN_PASSWORD",
                    "remove it from the environment once the first Super Administrator exists"));
        }
        if (!bool(config, "app.rate-limit.enabled")) {
            out.add(new Finding(Severity.WARNING, "RATE_LIMIT_ENABLED", "the API request limiter is switched off"));
        }
        return out;
    }

    private static String value(Function<String, String> config, String key) {
        String v = config.apply(key);
        return v == null ? "" : v.trim();
    }

    private static boolean bool(Function<String, String> config, String key) {
        return Boolean.parseBoolean(value(config, key));
    }

    private static boolean weak(String secret) {
        String lower = secret.toLowerCase(Locale.ROOT);
        return WEAK_MARKERS.stream().anyMatch(lower::contains);
    }
}
