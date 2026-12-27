package com.schoolmanagement.students.application.dto.request;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

/** Enroll (or re-admit) a student in a class of an academic year. */
public record EnrollRequest(@NotNull UUID classId, Boolean boarder, LocalDate enrollmentDate) {

    public boolean isBoarder() {
        return Boolean.TRUE.equals(boarder);
    }
}
