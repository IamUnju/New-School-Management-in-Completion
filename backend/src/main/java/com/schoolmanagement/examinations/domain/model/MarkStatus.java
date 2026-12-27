package com.schoolmanagement.examinations.domain.model;

/** A mark row: DRAFT until the sheet is submitted; ABSENT and EXEMPT rows never count in results. */
public enum MarkStatus {
    DRAFT,
    SUBMITTED,
    ABSENT,
    EXEMPT
}
