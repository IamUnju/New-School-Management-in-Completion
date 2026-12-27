package com.schoolmanagement.examinations.application.dto.response;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ExaminationNumberResponse(UUID id, UUID examinationId, String examinationName, UUID studentId,
                                        String studentName, String admissionNumber, String examinationNumber,
                                        String status, String issuedVia, OffsetDateTime issuedAt, String overrideReason,
                                        boolean reviewRequired, String reviewReason) {
}
