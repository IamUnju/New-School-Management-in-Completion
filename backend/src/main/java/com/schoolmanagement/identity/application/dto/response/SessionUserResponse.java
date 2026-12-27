package com.schoolmanagement.identity.application.dto.response;

import java.util.List;
import java.util.UUID;

public record SessionUserResponse(UUID userId, String username, String displayName, UUID schoolId, String schoolName,
                                  List<String> roles, List<String> permissions, boolean superAdministrator) {
}
