package com.schoolmanagement.students.domain.model;

/** Status of one year's enrollment. Only ACTIVE enrollments count for attendance, fees and examinations. */
public enum EnrollmentStatus {
    ACTIVE,
    PROMOTED,
    REPEATED,
    GRADUATED,
    TRANSFERRED,
    WITHDRAWN
}
