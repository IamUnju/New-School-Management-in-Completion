package com.schoolmanagement.identity.domain.exception;

import com.schoolmanagement.shared.security.AuthenticationFailedException;

/** Account deactivated or its school suspended. Reported to the user as a 401 with this message. */
public class AccountUnavailableException extends AuthenticationFailedException {

    public AccountUnavailableException(String message) {
        super(message);
    }
}
