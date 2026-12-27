package com.schoolmanagement.finance.domain;

import com.schoolmanagement.finance.domain.service.ControlNumbers;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ControlNumbersTest {

    @Test
    void formatIsSchoolCodeSixDigitsAndCheckDigit() {
        String number = ControlNumbers.format("kibo", 127);
        assertThat(number).startsWith("KIBO000127").hasSize(11);
        assertThat(ControlNumbers.isValid(number)).isTrue();
    }

    @Test
    void schoolCodesEndingInDigitsStillValidate() {
        assertThat(ControlNumbers.isValid(ControlNumbers.format("TT2574", 1))).isTrue();
    }

    @Test
    void aMistypedDigitIsDetected() {
        String number = ControlNumbers.format("KIBO", 4521);
        char last = number.charAt(number.length() - 1);
        String wrongCheck = number.substring(0, number.length() - 1) + (char) ('0' + (last - '0' + 1) % 10);
        String swapped = number.substring(0, 6) + number.charAt(7) + number.charAt(6) + number.substring(8);
        assertThat(ControlNumbers.isValid(wrongCheck)).isFalse();
        if (number.charAt(6) != number.charAt(7)) {
            assertThat(ControlNumbers.isValid(swapped)).isFalse();
        }
        assertThat(ControlNumbers.isValid("KIBO12")).isFalse();
        assertThat(ControlNumbers.isValid(null)).isFalse();
    }
}
