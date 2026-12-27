package com.schoolmanagement.core.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StreamRequest(@NotBlank @Size(max = 50) String name, @Size(max = 20) String code) {
}
