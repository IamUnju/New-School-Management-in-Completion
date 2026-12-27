package com.schoolmanagement.support;

import com.schoolmanagement.identity.OtpPurpose;
import com.schoolmanagement.identity.OtpSender;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Test OTP delivery: remembers the last code sent to each phone. */
public class CapturingOtpSender implements OtpSender {

    private final Map<String, String> lastCodeByPhone = new ConcurrentHashMap<>();

    @Override
    public void send(String phoneE164, String code, OtpPurpose purpose) {
        lastCodeByPhone.put(phoneE164, code);
    }

    public Optional<String> lastCode(String phoneE164) {
        return Optional.ofNullable(lastCodeByPhone.get(phoneE164));
    }

    public void clear(String phoneE164) {
        lastCodeByPhone.remove(phoneE164);
    }
}
