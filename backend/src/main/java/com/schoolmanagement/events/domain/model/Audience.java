package com.schoolmanagement.events.domain.model;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;

import java.util.UUID;

/** Value object: an audience row (type + class or grade level when needed). */
public record Audience(AudienceType type, UUID classId, UUID gradeLevelId) {

    public Audience {
        if (type == null) {
            throw new BusinessRuleViolationException("AUDIENCE", "Choose an audience.");
        }
        if (type == AudienceType.CLASS && classId == null) {
            throw new BusinessRuleViolationException("AUDIENCE_CLASS", "Choose the class.");
        }
        if (type == AudienceType.GRADE_LEVEL && gradeLevelId == null) {
            throw new BusinessRuleViolationException("AUDIENCE_GRADE", "Choose the grade level.");
        }
        if (type != AudienceType.CLASS) {
            classId = null;
        }
        if (type != AudienceType.GRADE_LEVEL) {
            gradeLevelId = null;
        }
    }

    /** True when a viewer described by the arguments is part of this audience. */
    public boolean includes(boolean staff, boolean parentOrStudent, java.util.Set<UUID> classIds, java.util.Set<UUID> gradeLevelIds) {
        return switch (type) {
            case ALL -> true;
            case STAFF -> staff;
            case PARENTS, STUDENTS -> parentOrStudent;
            case CLASS -> classIds.contains(classId);
            case GRADE_LEVEL -> gradeLevelIds.contains(gradeLevelId);
        };
    }
}
