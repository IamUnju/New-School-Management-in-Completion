package com.schoolmanagement.shared.domain;

import java.util.regex.Pattern;

/**
 * Normalises Tanzanian phone numbers to E.164 (+255XXXXXXXXX).
 * Accepts 0712345678, 712345678, 255712345678, +255 712 345 678 and similar.
 */
public final class PhoneNumbers {

    private static final Pattern E164_TZ = Pattern.compile("^\\+255[67]\\d{8}$");
    private static final Pattern E164_ANY = Pattern.compile("^\\+[1-9]\\d{7,14}$");

    private PhoneNumbers() {
    }

    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Phone number is required");
        }
        String cleaned = raw.replaceAll("[\\s\\-().]", "");
        if (cleaned.startsWith("00")) {
            cleaned = "+" + cleaned.substring(2);
        }
        String normalized;
        if (cleaned.startsWith("+")) {
            normalized = cleaned;
        } else if (cleaned.startsWith("255") && cleaned.length() == 12) {
            normalized = "+" + cleaned;
        } else if (cleaned.startsWith("0") && cleaned.length() == 10) {
            normalized = "+255" + cleaned.substring(1);
        } else if (cleaned.length() == 9 && (cleaned.startsWith("6") || cleaned.startsWith("7"))) {
            normalized = "+255" + cleaned;
        } else {
            throw new IllegalArgumentException("Unrecognised phone number: " + raw);
        }
        if (normalized.startsWith("+255") ? !E164_TZ.matcher(normalized).matches()
                : !E164_ANY.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid phone number: " + raw);
        }
        return normalized;
    }

    public static boolean isValid(String raw) {
        try {
            normalize(raw);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
