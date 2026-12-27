package com.schoolmanagement.communications.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** {@code app.communications.*}. */
@ConfigurationProperties("app.communications")
public record CommunicationsProperties(String defaultLanguage, Sms sms, Outbox outbox) {

    public CommunicationsProperties {
        defaultLanguage = defaultLanguage == null || defaultLanguage.isBlank() ? "sw" : defaultLanguage;
        sms = sms == null ? new Sms(null, null, null, null, null) : sms;
        outbox = outbox == null ? new Outbox(null, null, null) : outbox;
    }

    /** @param provider console, beem or africastalking */
    public record Sms(String provider, String senderId, Boolean logContent, Beem beem, AfricasTalking africastalking) {
        public Sms {
            provider = provider == null || provider.isBlank() ? "console" : provider.trim().toLowerCase();
            senderId = senderId == null || senderId.isBlank() ? "SHULE" : senderId;
            logContent = logContent != null && logContent;
            beem = beem == null ? new Beem(null, null, null) : beem;
            africastalking = africastalking == null ? new AfricasTalking(null, null, null) : africastalking;
        }
    }

    public record Beem(String apiKey, String secretKey, String url) {
    }

    public record AfricasTalking(String username, String apiKey, String url) {
    }

    public record Outbox(Integer batchSize, Integer maxAttempts, Duration pollInterval) {
        public Outbox {
            batchSize = batchSize == null ? 100 : batchSize;
            maxAttempts = maxAttempts == null ? 5 : maxAttempts;
            pollInterval = pollInterval == null ? Duration.ofSeconds(15) : pollInterval;
        }
    }
}
