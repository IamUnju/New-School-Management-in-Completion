package com.schoolmanagement.audit.application.dto.response;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ActivityLogResponse(UUID id, UUID userId, String action, String moduleName, String entityType,
                                  UUID entityId, String ipAddress, OffsetDateTime createdAt,
                                  String oldValues, String newValues) {
}
