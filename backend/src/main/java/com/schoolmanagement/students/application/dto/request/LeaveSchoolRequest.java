package com.schoolmanagement.students.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** The student leaves the school: transferred to another school or dropped out. */
public record LeaveSchoolRequest(@NotNull Outcome outcome, LocalDate date, @NotBlank @Size(max = 1000) String reason) {

    public enum Outcome {
        TRANSFERRED_OUT,
        DROPPED
    }
}
