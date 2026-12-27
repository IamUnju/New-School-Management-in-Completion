package com.schoolmanagement.identity.application.dto.response;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record UserResponse(UUID id, String username, String email, String phone, String firstName, String lastName,
                           boolean active, OffsetDateTime lastLoginAt, OffsetDateTime createdAt, List<RoleRef> roles) {
}
