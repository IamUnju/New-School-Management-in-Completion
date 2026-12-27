package com.schoolmanagement.examinations.domain.model;

/** DRAFT (teacher only) → PUBLISHED (visible; assignments accept submissions) → CLOSED. */
public enum AssessmentStatus {
    DRAFT,
    PUBLISHED,
    CLOSED
}
