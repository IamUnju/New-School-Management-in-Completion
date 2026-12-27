package com.schoolmanagement.hr.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record PositionRequest(@NotBlank @Size(max = 100) String name, UUID departmentId) {
}
