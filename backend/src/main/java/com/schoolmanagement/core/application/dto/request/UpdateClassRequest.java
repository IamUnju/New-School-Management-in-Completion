package com.schoolmanagement.core.application.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record UpdateClassRequest(@NotBlank @Size(max = 100) String name,
                                 @Min(1) @Max(500) Integer capacity,
                                 UUID classTeacherId,
                                 boolean active) {
}
