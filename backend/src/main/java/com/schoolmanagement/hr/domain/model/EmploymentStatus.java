package com.schoolmanagement.hr.domain.model;

public enum EmploymentStatus {
    ACTIVE,
    ON_LEAVE,
    SUSPENDED,
    TERMINATED,
    RETIRED;

    /** Staff who can teach, be class teachers or appear on a new timetable. */
    public boolean working() {
        return this == ACTIVE;
    }
}
