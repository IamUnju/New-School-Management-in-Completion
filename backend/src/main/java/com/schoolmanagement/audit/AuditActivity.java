package com.schoolmanagement.audit;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * An explicit audit entry (logins, approvals, overrides, ...). Entity changes on {@code @AuditedEntity}
 * classes are recorded automatically and do not need this.
 *
 * @param schoolId   school the action belongs to (null for platform actions)
 * @param userId     acting user (null for system jobs or anonymous attempts)
 * @param oldValues  optional previous values
 * @param newValues  optional new values / details
 */
public record AuditActivity(UUID schoolId, UUID userId, AuditAction action, String moduleName, String entityType,
                            UUID entityId, Map<String, Object> oldValues, Map<String, Object> newValues) {

    public AuditActivity {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(moduleName, "moduleName");
    }

    public static AuditActivity of(UUID schoolId, UUID userId, AuditAction action, String moduleName,
                                   String entityType, UUID entityId) {
        return new AuditActivity(schoolId, userId, action, moduleName, entityType, entityId, null, null);
    }

    public AuditActivity withDetails(Map<String, Object> details) {
        return new AuditActivity(schoolId, userId, action, moduleName, entityType, entityId, oldValues, details);
    }
}
