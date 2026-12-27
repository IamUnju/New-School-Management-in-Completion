package com.schoolmanagement.core.application.dto.response;

import java.util.UUID;

public record GradeLevelResponse(UUID id, String name, String code, int sequenceNumber) {
}
