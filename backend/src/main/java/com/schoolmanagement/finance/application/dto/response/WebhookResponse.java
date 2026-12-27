package com.schoolmanagement.finance.application.dto.response;

import java.util.UUID;

/** @param status RECORDED, DUPLICATE (already recorded, nothing changed) or IGNORED (failed transaction) */
public record WebhookResponse(String status, UUID paymentId, String receiptNumber) {
}
