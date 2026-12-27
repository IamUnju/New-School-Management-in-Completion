package com.schoolmanagement.students.application.dto.request;

import com.schoolmanagement.students.domain.model.MedicalRecordType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MedicalRecordRequest(@NotNull MedicalRecordType recordType, @NotBlank @Size(max = 2000) String description) {
}
