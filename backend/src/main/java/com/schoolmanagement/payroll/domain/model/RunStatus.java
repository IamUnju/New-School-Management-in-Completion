package com.schoolmanagement.payroll.domain.model;

/** DRAFT → CALCULATED → APPROVED → PAID; DRAFT or CALCULATED runs can be CANCELLED. */
public enum RunStatus {
    DRAFT,
    CALCULATED,
    APPROVED,
    PAID,
    CANCELLED
}
