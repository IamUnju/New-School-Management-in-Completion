package com.schoolmanagement.academics.application.dto.request;

import com.schoolmanagement.academics.domain.model.CombinationSubjectType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CombinationRequest(@NotBlank @Size(max = 20) String code, @Size(max = 150) String name,
                                 @NotNull UUID levelId, @Valid @NotEmpty List<Item> subjects) {

    public record Item(@NotNull UUID subjectId, @NotNull CombinationSubjectType type) {
    }
}
