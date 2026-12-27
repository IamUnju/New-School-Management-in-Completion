package com.schoolmanagement.communications.application.port;

/** Sends one SMS (Beem Africa, Africa's Talking, or the console for development). */
public interface SmsProvider {

    String name();

    SmsResult send(String phoneE164, String message);

    /** @param accepted the provider took the message; otherwise {@code error} says why */
    record SmsResult(boolean accepted, String providerReference, String error) {
        public static SmsResult ok(String reference) {
            return new SmsResult(true, reference, null);
        }

        public static SmsResult failed(String error) {
            return new SmsResult(false, null, error);
        }
    }
}
