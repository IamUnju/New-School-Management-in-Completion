package com.schoolmanagement.finance.application.dto.response;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record ReversalRequestResponse(UUID id, UUID paymentId, String receiptNumber, UUID studentId, String studentName,
                                      BigDecimal amount, String methodName, String paymentReference, String reason,
                                      UUID requestedBy, String requestedByName, OffsetDateTime requestedAt, String status,
                                      UUID decidedBy, String decidedByName, OffsetDateTime decidedAt, String decisionNote) {
}
