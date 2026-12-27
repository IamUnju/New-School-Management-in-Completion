package com.schoolmanagement.payroll.domain.model;

/** EARNING adds to gross pay, DEDUCTION comes out of pay, EMPLOYER_CONTRIBUTION is paid by the school on top (NSSF employer share, WCF, SDL). */
public enum ComponentType {
    EARNING,
    DEDUCTION,
    EMPLOYER_CONTRIBUTION
}
