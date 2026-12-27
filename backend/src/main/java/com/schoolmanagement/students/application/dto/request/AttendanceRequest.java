package com.schoolmanagement.students.application.dto.request;

import com.schoolmanagement.students.domain.model.AttendanceStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** A class register for one day. Students not listed keep their existing mark. */
public record AttendanceRequest(@NotNull UUID classId, @NotNull LocalDate date,
                                @Valid @NotEmpty @Size(max = 500) List<Entry> entries) {

    public record Entry(@NotNull UUID studentId, @NotNull AttendanceStatus status, @Size(max = 500) String remarks) {
    }
}
