package com.schoolmanagement.identity.domain.service;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;

import java.util.Locale;

/** Password rules: 8–128 characters, at least one letter and one digit, not the username. */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 128;

    private PasswordPolicy() {
    }

    public static void validate(String password, String username) {
        if (password == null || password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw new BusinessRuleViolationException("PASSWORD_LENGTH",
                    "Password must be between " + MIN_LENGTH + " and " + MAX_LENGTH + " characters.");
        }
        if (password.chars().noneMatch(Character::isLetter) || password.chars().noneMatch(Character::isDigit)) {
            throw new BusinessRuleViolationException("PASSWORD_WEAK", "Password must contain letters and digits.");
        }
        if (username != null && password.toLowerCase(Locale.ROOT).contains(username.toLowerCase(Locale.ROOT))) {
            throw new BusinessRuleViolationException("PASSWORD_CONTAINS_USERNAME", "Password must not contain the username.");
        }
    }
}
