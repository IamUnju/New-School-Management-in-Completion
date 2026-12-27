package com.schoolmanagement.examinations.application.dto.response;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A student enrolled for the examination's year, with fee clearance and examination number.
 *
 * @param requiredPercent the rule's minimum (null when no rule applies to the grade level)
 * @param paidPercent     percent paid as the rule measures it (with or without arrears)
 * @param cleared         fees meet the rule
 */
public record CandidateResponse(UUID studentId, String studentName, String admissionNumber, UUID classId, String className,
                                UUID gradeLevelId, BigDecimal billed, BigDecimal paid, BigDecimal arrears,
                                BigDecimal paidPercent, BigDecimal requiredPercent, boolean cleared,
                                Number number) {

    public record Number(UUID id, String examinationNumber, String status, String issuedVia, OffsetDateTime issuedAt,
                         String overrideReason, String overrideByName, boolean reviewRequired, String reviewReason) {
    }
}
