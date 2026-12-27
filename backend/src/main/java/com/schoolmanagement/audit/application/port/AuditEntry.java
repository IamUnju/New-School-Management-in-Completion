package com.schoolmanagement.audit.application.port;

import java.util.Map;
import java.util.UUID;

/** A fully resolved audit row (activity log + optional record change) ready to be written. */
public record AuditEntry(UUID schoolId, UUID userId, String action, String moduleName, String entityType,
                         UUID entityId, String ipAddress, Map<String, Object> oldValues, Map<String, Object> newValues) {
}
