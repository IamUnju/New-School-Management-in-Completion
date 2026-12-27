package com.schoolmanagement.academics.application.dto.request;

import java.util.UUID;

/** null clears the combination. */
public record CombinationAssignmentRequest(UUID combinationId) {
}
