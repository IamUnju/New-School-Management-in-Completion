package com.schoolmanagement.accounting.domain.model;

/** Account classes. Assets and expenses have a debit normal balance; the others a credit normal balance. */
public enum AccountType {
    ASSET, LIABILITY, EQUITY, INCOME, EXPENSE;

    public boolean debitNormal() {
        return this == ASSET || this == EXPENSE;
    }
}
