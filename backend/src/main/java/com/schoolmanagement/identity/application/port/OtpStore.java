package com.schoolmanagement.identity.application.port;

import java.time.Duration;
import java.util.Optional;

/** Short-lived storage of hashed one-time codes (Redis). */
public interface OtpStore {

    void save(String key, String codeHash, Duration ttl);

    Optional<StoredOtp> find(String key);

    /** Increments the failed-attempt counter and returns the new value. */
    int incrementAttempts(String key);

    void delete(String key);

    record StoredOtp(String codeHash, int attempts) {
    }
}
