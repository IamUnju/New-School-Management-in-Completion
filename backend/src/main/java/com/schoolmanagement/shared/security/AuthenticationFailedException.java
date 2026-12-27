package com.schoolmanagement.shared.security;

/** Credentials, token or code rejected. Mapped to HTTP 401 with a generic message. */
public class AuthenticationFailedException extends RuntimeException {

    public AuthenticationFailedException(String message) {
        super(message);
    }
}
