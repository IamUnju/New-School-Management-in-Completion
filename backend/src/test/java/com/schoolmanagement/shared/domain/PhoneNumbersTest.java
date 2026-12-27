package com.schoolmanagement.shared.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PhoneNumbersTest {

    @ParameterizedTest
    @ValueSource(strings = {"0712345678", "712345678", "255712345678", "+255712345678", "+255 712 345 678",
            "0712-345-678", "00255712345678"})
    void normalizesTanzanianNumbersToE164(String raw) {
        assertThat(PhoneNumbers.normalize(raw)).isEqualTo("+255712345678");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "12345", "0812345678", "+2557123", "abc"})
    void rejectsInvalidNumbers(String raw) {
        assertThatThrownBy(() -> PhoneNumbers.normalize(raw)).isInstanceOf(IllegalArgumentException.class);
        assertThat(PhoneNumbers.isValid(raw)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"+254712345678", "+12025550123"})
    void acceptsForeignE164(String raw) {
        assertThat(PhoneNumbers.normalize(raw)).isEqualTo(raw);
    }
}
