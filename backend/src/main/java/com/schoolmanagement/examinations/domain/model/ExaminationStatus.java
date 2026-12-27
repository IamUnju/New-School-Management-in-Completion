package com.schoolmanagement.examinations.domain.model;

import java.util.EnumSet;
import java.util.Set;

/** PLANNED → REGISTRATION_OPEN → IN_PROGRESS → MARKING → RESULTS_PUBLISHED → CLOSED. */
public enum ExaminationStatus {
    PLANNED,
    REGISTRATION_OPEN,
    IN_PROGRESS,
    MARKING,
    RESULTS_PUBLISHED,
    CLOSED;

    /** Statuses in which examination numbers are issued (automatically or by override). */
    public static final Set<ExaminationStatus> ISSUING = EnumSet.of(REGISTRATION_OPEN, IN_PROGRESS);

    public boolean issuesNumbers() {
        return ISSUING.contains(this);
    }

    /** The next status in the life cycle (CLOSED has none). */
    public ExaminationStatus next() {
        return this == CLOSED ? CLOSED : values()[ordinal() + 1];
    }
}
