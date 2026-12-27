package com.schoolmanagement.identity.domain;

import com.schoolmanagement.identity.domain.service.PasswordPolicy;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordPolicyTest {

    @ParameterizedTest
    @ValueSource(strings = {"short1", "onlyletters", "1234567890", ""})
    void rejectsWeakPasswords(String password) {
        assertThatThrownBy(() -> PasswordPolicy.validate(password, "juma"))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void rejectsPasswordContainingUsername() {
        assertThatThrownBy(() -> PasswordPolicy.validate("Juma2026pass", "juma"))
                .hasMessageContaining("username");
    }

    @Test
    void acceptsReasonablePassword() {
        assertThatCode(() -> PasswordPolicy.validate("Shule2026Bora", "juma")).doesNotThrowAnyException();
    }
}
