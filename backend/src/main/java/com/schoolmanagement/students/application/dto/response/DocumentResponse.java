package com.schoolmanagement.students.application.dto.response;

import java.time.OffsetDateTime;
import java.util.UUID;

public record DocumentResponse(UUID id, String documentType, String fileName, OffsetDateTime uploadedAt) {
}
