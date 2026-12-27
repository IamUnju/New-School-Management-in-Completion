package com.schoolmanagement.students.application.dto.response;

import java.util.List;
import java.util.UUID;

public record PromotionResultResponse(int promoted, int repeated, int graduated, int withdrawn, int skipped,
                                      List<Skipped> skippedStudents) {

    public record Skipped(UUID studentId, String fullName, String reason) {
    }
}
