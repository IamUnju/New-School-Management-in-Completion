package com.schoolmanagement.hr.application.dto.request;

import com.schoolmanagement.hr.domain.model.EmploymentStatus;
import jakarta.validation.constraints.NotNull;

public record EmployeeStatusRequest(@NotNull EmploymentStatus status) {
}
