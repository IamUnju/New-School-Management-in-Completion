package com.schoolmanagement.students.application.dto.response;

import java.time.OffsetDateTime;
import java.util.UUID;

public record MedicalRecordResponse(UUID id, String recordType, String description, OffsetDateTime recordedAt) {
}
