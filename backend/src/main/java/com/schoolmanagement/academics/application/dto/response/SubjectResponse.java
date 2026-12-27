package com.schoolmanagement.academics.application.dto.response;

import java.util.UUID;

public record SubjectResponse(UUID id, String code, String name, String category, String description, boolean active) {
}
