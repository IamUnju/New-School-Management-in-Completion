package com.schoolmanagement.communications.infrastructure.adapter;

import com.schoolmanagement.communications.application.port.SmsProvider;
import com.schoolmanagement.identity.OtpPurpose;
import com.schoolmanagement.identity.OtpSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Sends sign-in and password-reset codes straight through the SMS provider. Codes are not stored in the outbox.
 */
@Component
class SmsOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(SmsOtpSender.class);

    private final SmsProvider sms;

    SmsOtpSender(SmsProvider sms) {
        this.sms = sms;
    }

    @Override
    public void send(String phoneE164, String code, OtpPurpose purpose) {
        String text = purpose == OtpPurpose.PASSWORD_RESET
                ? "Msimbo wa kubadili nenosiri: " + code + ". Your password reset code: " + code + ". (5 min)"
                : "Msimbo wako wa kuingia: " + code + ". Your sign-in code: " + code + ". (5 min)";
        SmsProvider.SmsResult result = sms.send(phoneE164, text);
        if (!result.accepted()) {
            log.warn("Could not send {} code by SMS: {}", purpose, result.error());
        }
    }
}
