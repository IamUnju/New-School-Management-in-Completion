package com.schoolmanagement.shared.web;

import java.time.Duration;

/** Too many attempts. Mapped to HTTP 429 with a Retry-After header. */
public class RateLimitExceededException extends RuntimeException {

    private final Duration retryAfter;

    public RateLimitExceededException(String message, Duration retryAfter) {
        super(message);
        this.retryAfter = retryAfter;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }
}
