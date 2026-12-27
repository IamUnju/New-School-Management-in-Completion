package com.schoolmanagement.finance.domain.model;

/** DRAFT (editable) → ACTIVE (used for invoicing; one per year and grade level) → ARCHIVED. */
public enum FeeStructureStatus {
    DRAFT,
    ACTIVE,
    ARCHIVED
}
