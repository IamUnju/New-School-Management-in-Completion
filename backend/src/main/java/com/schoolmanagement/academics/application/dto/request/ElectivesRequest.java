package com.schoolmanagement.academics.application.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

public record ElectivesRequest(@NotNull @Size(max = 20) Set<UUID> classSubjectIds) {
}
