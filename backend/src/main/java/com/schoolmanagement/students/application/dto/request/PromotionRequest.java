package com.schoolmanagement.students.application.dto.request;

import com.schoolmanagement.students.domain.service.PromotionPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Year-end promotion from one academic year to the next. Without {@code decisions} this is a preview
 * request; on confirm, students without an explicit decision get the default (promote, or graduate in
 * the final grade). {@code gradeLevelId} limits the run to one grade level.
 */
public record PromotionRequest(@NotNull UUID fromAcademicYearId, @NotNull UUID toAcademicYearId, UUID gradeLevelId,
                               @Valid List<Decision> decisions) {

    public record Decision(@NotNull UUID studentId, @NotNull PromotionPolicy.Decision decision, UUID targetClassId) {
    }
}
