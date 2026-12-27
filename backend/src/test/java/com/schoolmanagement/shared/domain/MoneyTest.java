package com.schoolmanagement.shared.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyTest {

    @Test
    void normalizesToScaleTwoHalfUp() {
        assertThat(Money.normalize(new BigDecimal("10.005"))).isEqualByComparingTo("10.01");
        assertThat(Money.normalize(new BigDecimal("10.004"))).isEqualByComparingTo("10.00");
        assertThat(Money.normalize(null)).isEqualTo(Money.ZERO);
        assertThat(Money.of("5").scale()).isEqualTo(2);
    }

    @Test
    void sumsIgnoringNulls() {
        assertThat(Money.sum(java.util.Arrays.asList(Money.of("100.50"), null, Money.of("49.50"))))
                .isEqualByComparingTo("150.00");
        assertThat(Money.sum(List.of())).isEqualTo(Money.ZERO);
    }

    @Test
    void computesPercentageOfMarksNotOutOfHundred() {
        assertThat(Money.percentage(new BigDecimal("37"), new BigDecimal("50"))).isEqualByComparingTo("74.00");
        assertThat(Money.percentage(new BigDecimal("1"), new BigDecimal("3"))).isEqualByComparingTo("33.33");
    }

    @Test
    void percentageOfZeroWholeDependsOnMeaning() {
        assertThat(Money.percentage(Money.ZERO, Money.ZERO)).isEqualByComparingTo("0.00");
        assertThat(Money.percentage(Money.ZERO, Money.ZERO, true)).isEqualByComparingTo("100.00");
    }

    @Test
    void minAndSigns() {
        assertThat(Money.min(Money.of("10"), Money.of("7.5"))).isEqualByComparingTo("7.50");
        assertThat(Money.isPositive(Money.of("0.01"))).isTrue();
        assertThat(Money.isZero(null)).isTrue();
    }
}
