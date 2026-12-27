package com.schoolmanagement.students.application.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Suspend or reinstate a student. */
public record ChangeStatusRequest(@NotNull Status status, @Size(max = 1000) String reason) {

    public enum Status {
        ACTIVE,
        SUSPENDED
    }
}
