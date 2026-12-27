package com.schoolmanagement.shared.domain;

/** Thrown when a domain rule is violated. Mapped to HTTP 422 with an RFC 7807 body. */
public class BusinessRuleViolationException extends RuntimeException {

    private final String code;

    public BusinessRuleViolationException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
