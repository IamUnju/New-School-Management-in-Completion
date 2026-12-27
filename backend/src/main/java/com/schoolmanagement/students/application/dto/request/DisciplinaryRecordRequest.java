package com.schoolmanagement.students.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record DisciplinaryRecordRequest(@NotNull LocalDate incidentDate, @NotBlank @Size(max = 2000) String description,
                                        @Size(max = 2000) String actionTaken) {
}
