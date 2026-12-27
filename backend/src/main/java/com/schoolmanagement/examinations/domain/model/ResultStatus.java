package com.schoolmanagement.examinations.domain.model;

/** Computed results: PENDING → APPROVED (or REJECTED for correction) → PUBLISHED. */
public enum ResultStatus {
    PENDING,
    APPROVED,
    REJECTED,
    PUBLISHED
}
