package com.schoolmanagement.hr.domain.model;

/** PENDING → APPROVED or REJECTED; a request can be CANCELLED before it starts. */
public enum LeaveStatus {
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED
}
