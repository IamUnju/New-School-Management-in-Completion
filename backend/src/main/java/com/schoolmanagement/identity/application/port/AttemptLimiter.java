package com.schoolmanagement.identity.application.port;

import java.time.Duration;

/** Fixed-window counters for rate limiting (Redis). */
public interface AttemptLimiter {

    /** Increments the counter for the key (starting the window on first use) and returns the new count. */
    long increment(String key, Duration window);

    long count(String key);

    void reset(String key);

    /** Sets the key only if absent, for the given time. Returns false if it was already set (cooldown active). */
    boolean acquireCooldown(String key, Duration cooldown);
}
