package com.schoolmanagement.students.domain.model;

/** Lifecycle of a student at the school (students.students.status). */
public enum StudentStatus {
    ACTIVE,
    GRADUATED,
    TRANSFERRED_OUT,
    DROPPED,
    SUSPENDED;

    /** Students who have left the school can no longer be enrolled, promoted or marked present. */
    public boolean hasLeft() {
        return this == GRADUATED || this == TRANSFERRED_OUT || this == DROPPED;
    }
}
