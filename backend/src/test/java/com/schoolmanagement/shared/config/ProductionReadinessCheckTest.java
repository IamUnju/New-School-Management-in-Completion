package com.schoolmanagement.shared.config;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The prod profile refuses development-only settings. */
class ProductionReadinessCheckTest {

    private static Map<String, String> safe() {
        Map<String, String> c = new HashMap<>();
        c.put("app.security.jwt.secret", "q8Vb3kZ1xM0rT7yLp2Ws9Nd4Hf6Jc5Ga1Ue8Ri3Ok0Pl");
        c.put("app.security.cors.allowed-origins", "https://shule.example.co.tz");
        c.put("app.finance.gateway.provider", "AGGREGATOR");
        c.put("app.finance.gateway.webhook-secret", "Zx7Lq2Wm9Rt4Yb8Nc1Vd6Hf3Jk5Gs0Pa");
        c.put("app.finance.gateway.base-url", "https://api.aggregator.example");
        c.put("app.identity.otp.log-codes", "false");
        c.put("app.communications.sms.log-content", "false");
        c.put("spring.datasource.password", "Vq4mT9xL2rB7nW");
        c.put("spring.data.redis.password", "Rk3pZ8wQ5tY1");
        c.put("app.communications.sms.provider", "beem");
        c.put("app.storage.provider", "minio");
        c.put("springdoc.api-docs.enabled", "false");
        c.put("springdoc.swagger-ui.enabled", "false");
        c.put("app.rate-limit.enabled", "true");
        return c;
    }

    private static List<ProductionReadinessCheck.Finding> check(Map<String, String> config) {
        return ProductionReadinessCheck.evaluate(config::get);
    }

    private static List<String> errors(Map<String, String> config) {
        return check(config).stream().filter(f -> f.severity() == ProductionReadinessCheck.Severity.ERROR)
                .map(ProductionReadinessCheck.Finding::setting).toList();
    }

    @Test
    void aProperProductionConfigurationPasses() {
        assertThat(check(safe())).isEmpty();
    }

    @Test
    void developmentSecretsAndTheFakeGatewayAreRefused() {
        Map<String, String> c = safe();
        c.put("app.security.jwt.secret", "dev-only-secret-change-me-0123456789abcdef0123456789");
        c.put("app.finance.gateway.provider", "FAKE");
        c.put("spring.datasource.password", "school");
        c.put("spring.data.redis.password", "");
        assertThat(errors(c)).containsExactlyInAnyOrder("JWT_SECRET", "PAYMENT_GATEWAY_PROVIDER", "DB_PASSWORD", "REDIS_PASSWORD");
    }

    @Test
    void corsMustListHttpsOriginsOnly() {
        Map<String, String> c = safe();
        c.put("app.security.cors.allowed-origins", "https://shule.example.co.tz, http://localhost:5173,*");
        assertThat(errors(c)).containsExactly("CORS_ALLOWED_ORIGINS", "CORS_ALLOWED_ORIGINS");
    }

    @Test
    void aRealGatewayNeedsItsSigningSecretAndAddress() {
        Map<String, String> c = safe();
        c.put("app.finance.gateway.webhook-secret", "short");
        c.remove("app.finance.gateway.base-url");
        assertThat(errors(c)).containsExactlyInAnyOrder("PAYMENT_WEBHOOK_SECRET", "PAYMENT_GATEWAY_BASE_URL");
    }

    @Test
    void loggedSignInCodesAreRefused() {
        Map<String, String> c = safe();
        c.put("app.identity.otp.log-codes", "true");
        c.put("app.communications.sms.log-content", "true");
        assertThat(errors(c)).containsExactlyInAnyOrder("app.identity.otp.log-codes", "SMS_LOG_CONTENT");
    }

    @Test
    void weakerChoicesAreOnlyWarnings() {
        Map<String, String> c = safe();
        c.put("app.communications.sms.provider", "console");
        c.put("app.storage.provider", "local");
        c.put("springdoc.swagger-ui.enabled", "true");
        c.put("app.identity.bootstrap.super-admin-password", "FirstStart2027!");
        assertThat(errors(c)).isEmpty();
        assertThat(check(c)).extracting(ProductionReadinessCheck.Finding::setting)
                .containsExactlyInAnyOrder("SMS_PROVIDER", "STORAGE_PROVIDER", "SWAGGER_ENABLED", "BOOTSTRAP_SUPERADMIN_PASSWORD");
    }
}
