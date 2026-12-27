package com.schoolmanagement.examinations.application.dto.response;

/** Result of an eligibility run: numbers issued now, students still not cleared, students already holding a number. */
public record EvaluationResponse(int issued, int notCleared, int alreadyIssued, int withoutRule) {
}
