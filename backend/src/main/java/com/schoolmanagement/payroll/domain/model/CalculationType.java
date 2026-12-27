package com.schoolmanagement.payroll.domain.model;

/** How a component's amount is found from its effective-dated rates. */
public enum CalculationType {
    FIXED,
    PERCENT_OF_BASIC,
    PERCENT_OF_GROSS,
    TAX_TABLE
}
