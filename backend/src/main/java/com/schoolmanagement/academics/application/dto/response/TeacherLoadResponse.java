package com.schoolmanagement.academics.application.dto.response;

import java.util.UUID;

/** A teacher with their assigned weekly periods in a year. */
public record TeacherLoadResponse(UUID employeeId, String employeeNumber, String fullName, String status,
                                  String specialization, Integer maxPeriodsPerWeek, int assignedPeriods,
                                  int classSubjects) {
}
