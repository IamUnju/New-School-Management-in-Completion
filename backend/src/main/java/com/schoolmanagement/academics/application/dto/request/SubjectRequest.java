package com.schoolmanagement.academics.application.dto.request;

import com.schoolmanagement.academics.domain.model.SubjectCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubjectRequest(@NotBlank @Size(max = 30) String code, @NotBlank @Size(max = 150) String name,
                             SubjectCategory category, @Size(max = 1000) String description, Boolean active) {
}
