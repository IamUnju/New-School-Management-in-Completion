package com.schoolmanagement.communications.application.dto.response;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record NotificationResponse(UUID id, String type, String channel, String languageCode, String title,
                                   String message, OffsetDateTime createdAt, List<Recipient> recipients) {

    public record Recipient(UUID id, String name, String phone, String status, int attempts, OffsetDateTime nextAttemptAt,
                            OffsetDateTime sentAt, String lastError) {
    }
}
