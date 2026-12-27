package com.schoolmanagement.accounting.domain.model;

/** Where money is received or paid from; each maps to a system asset account. */
public enum CashAccount {
    CASH, BANK, MOBILE;

    /** Payment method code (finance.payment_methods.method_code) to cash account. */
    public static CashAccount ofPaymentMethod(String methodCode) {
        if (methodCode == null) {
            return BANK;
        }
        return switch (methodCode.toUpperCase()) {
            case "CASH" -> CASH;
            case "BANK", "GEPG", "CHEQUE" -> BANK;
            default -> MOBILE;
        };
    }
}
