package com.schoolmanagement.core.application.dto.response;

import java.util.UUID;

public record StreamResponse(UUID id, String name, String code) {
}
