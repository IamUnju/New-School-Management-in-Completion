package com.schoolmanagement.academics.application.dto.response;

import java.util.List;
import java.util.UUID;

/** The subjects of one enrollment: compulsory class subjects, chosen electives and the A-Level combination. */
public record StudentSubjectsResponse(UUID enrollmentId, UUID classId, String className, String levelCode,
                                      UUID combinationId, List<Item> subjects) {

    public record Item(UUID classSubjectId, UUID subjectId, String subjectCode, String subjectName, boolean compulsory,
                       boolean selected) {
    }
}
