package com.schoolmanagement.core.application.dto.response;

import java.util.List;
import java.util.UUID;

public record EducationLevelResponse(UUID id, String name, String code, int sequenceNumber,
                                     List<GradeLevelResponse> gradeLevels) {
}
