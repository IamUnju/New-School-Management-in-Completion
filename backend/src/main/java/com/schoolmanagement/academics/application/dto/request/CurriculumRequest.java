package com.schoolmanagement.academics.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

/** {@code levelIds}: the education levels the curriculum covers (replaces the current set on update). */
public record CurriculumRequest(@NotBlank @Size(max = 30) String code, @NotBlank @Size(max = 150) String name,
                                @Size(max = 1000) String description, Set<UUID> levelIds) {
}
