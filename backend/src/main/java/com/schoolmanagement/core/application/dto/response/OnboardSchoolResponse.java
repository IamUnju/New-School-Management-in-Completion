package com.schoolmanagement.core.application.dto.response;

import java.util.UUID;

public record OnboardSchoolResponse(SchoolResponse school, UUID administratorUserId, String administratorUsername) {
}
