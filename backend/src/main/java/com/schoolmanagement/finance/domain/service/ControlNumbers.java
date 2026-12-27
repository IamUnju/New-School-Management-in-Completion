package com.schoolmanagement.finance.domain.service;

import java.util.Locale;

/**
 * Permanent payment reference of a student: school code + 6-digit sequence + a Luhn check digit, e.g. KIBO0000127.
 * School codes are unique, so control numbers are unique across schools; the check digit catches most typing
 * mistakes made on a phone or at the bank.
 */
public final class ControlNumbers {

    private ControlNumbers() {
    }

    public static String format(String schoolCode, long sequence) {
        String digits = String.format("%06d", sequence);
        return schoolCode.toUpperCase(Locale.ROOT) + digits + checkDigit(digits);
    }

    public static boolean isValid(String controlNumber) {
        if (controlNumber == null) {
            return false;
        }
        String value = controlNumber.trim().toUpperCase(Locale.ROOT);
        if (value.length() < 8 || !value.substring(value.length() - 7).chars().allMatch(Character::isDigit)) {
            return false;
        }
        String digits = value.substring(value.length() - 7, value.length() - 1);
        return checkDigit(digits) == value.charAt(value.length() - 1) - '0';
    }

    static int checkDigit(String digits) {
        int sum = 0;
        boolean doubleIt = true;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (doubleIt) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
            doubleIt = !doubleIt;
        }
        return (10 - sum % 10) % 10;
    }
}
