package com.schoolmanagement.core.application.dto.response;

import java.util.UUID;

public record ClassroomResponse(UUID id, String name, String code, String roomType, Integer capacity) {
}
