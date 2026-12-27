package com.schoolmanagement.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Objects;

/**
 * BigDecimal helpers for money and marks. All monetary values use scale 2 and HALF_UP rounding.
 * Never use double for money or marks.
 */
public final class Money {

    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    public static final String DEFAULT_CURRENCY = "TZS";
    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(SCALE, ROUNDING);
    public static final BigDecimal HUNDRED = new BigDecimal("100");

    private Money() {
    }

    public static BigDecimal of(String value) {
        return normalize(new BigDecimal(value));
    }

    public static BigDecimal of(long value) {
        return normalize(BigDecimal.valueOf(value));
    }

    public static BigDecimal normalize(BigDecimal value) {
        return value == null ? ZERO : value.setScale(SCALE, ROUNDING);
    }

    public static BigDecimal add(BigDecimal a, BigDecimal b) {
        return normalize(normalize(a).add(normalize(b)));
    }

    public static BigDecimal subtract(BigDecimal a, BigDecimal b) {
        return normalize(normalize(a).subtract(normalize(b)));
    }

    public static BigDecimal sum(Collection<BigDecimal> values) {
        return values.stream().filter(Objects::nonNull).reduce(ZERO, Money::add);
    }

    public static BigDecimal min(BigDecimal a, BigDecimal b) {
        return normalize(a).compareTo(normalize(b)) <= 0 ? normalize(a) : normalize(b);
    }

    public static boolean isPositive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }

    public static boolean isZero(BigDecimal value) {
        return value == null || value.signum() == 0;
    }

    /**
     * Returns part / whole as a percentage with scale 2 (e.g. 37 / 50 = 74.00).
     * Returns 0.00 when whole is zero, and 100.00 when nothing was owed (whole is zero) and
     * {@code zeroWholeIsFull} is true, which is the right answer for "percent of fees paid".
     */
    public static BigDecimal percentage(BigDecimal part, BigDecimal whole, boolean zeroWholeIsFull) {
        if (isZero(whole)) {
            return zeroWholeIsFull ? normalize(HUNDRED) : ZERO;
        }
        return normalize(part).multiply(HUNDRED).divide(normalize(whole), SCALE, ROUNDING);
    }

    public static BigDecimal percentage(BigDecimal part, BigDecimal whole) {
        return percentage(part, whole, false);
    }
}
