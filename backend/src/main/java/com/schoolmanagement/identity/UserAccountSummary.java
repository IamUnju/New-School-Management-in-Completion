package com.schoolmanagement.identity;

import java.util.UUID;

public record UserAccountSummary(UUID userId, UUID schoolId, String username, String displayName, String phone,
                                 boolean active) {
}
