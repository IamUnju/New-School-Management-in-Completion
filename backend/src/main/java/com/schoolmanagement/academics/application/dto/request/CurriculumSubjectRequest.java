package com.schoolmanagement.academics.application.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CurriculumSubjectRequest(@NotNull UUID gradeLevelId, @NotNull UUID subjectId, boolean compulsory) {
}
