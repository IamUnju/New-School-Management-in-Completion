package com.schoolmanagement.identity;

/**
 * Delivers one-time sign-in and password-reset codes (SPI). The communications module implements it with the
 * configured SMS provider, sending immediately (codes never go through the stored outbox).
 */
public interface OtpSender {

    void send(String phoneE164, String code, OtpPurpose purpose);
}
