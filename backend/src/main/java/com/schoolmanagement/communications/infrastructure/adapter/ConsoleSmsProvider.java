package com.schoolmanagement.communications.infrastructure.adapter;

import com.schoolmanagement.communications.application.port.SmsProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/** Development provider: writes messages to the log (full text only when log-content is on). */
class ConsoleSmsProvider implements SmsProvider {

    private static final Logger log = LoggerFactory.getLogger(ConsoleSmsProvider.class);

    private final boolean logContent;

    ConsoleSmsProvider(boolean logContent) {
        this.logContent = logContent;
    }

    @Override
    public String name() {
        return "console";
    }

    @Override
    public SmsResult send(String phoneE164, String message) {
        String reference = "CONSOLE-" + UUID.randomUUID();
        if (logContent) {
            log.info("[SMS to {}] {}", phoneE164, message);
        } else {
            log.info("[SMS to {}***] {} characters (content hidden)", phoneE164.substring(0, Math.min(7, phoneE164.length())),
                    message.length());
        }
        return SmsResult.ok(reference);
    }
}
