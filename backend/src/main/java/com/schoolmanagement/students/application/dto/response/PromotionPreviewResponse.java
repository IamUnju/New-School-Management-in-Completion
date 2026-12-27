package com.schoolmanagement.students.application.dto.response;

import java.util.List;
import java.util.UUID;

/**
 * Preview of a promotion run. Each row has the suggested decision and target class; {@code problem} is set
 * when the row cannot be processed as suggested (e.g. NO_TARGET_CLASS, ALREADY_ENROLLED).
 */
public record PromotionPreviewResponse(UUID fromAcademicYearId, String fromAcademicYearName, UUID toAcademicYearId,
                                       String toAcademicYearName, List<Row> rows, List<TargetClass> targetClasses) {

    public record Row(UUID studentId, String admissionNumber, String fullName, UUID currentClassId,
                      String currentClassName, UUID gradeLevelId, String gradeLevelName, boolean finalGrade,
                      String decision, UUID targetClassId, String targetClassName, String problem) {
    }

    public record TargetClass(UUID classId, String name, UUID gradeLevelId) {
    }
}
