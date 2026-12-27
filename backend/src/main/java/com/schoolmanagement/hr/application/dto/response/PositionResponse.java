package com.schoolmanagement.hr.application.dto.response;

import java.util.UUID;

public record PositionResponse(UUID id, String name, UUID departmentId, String departmentName) {
}
