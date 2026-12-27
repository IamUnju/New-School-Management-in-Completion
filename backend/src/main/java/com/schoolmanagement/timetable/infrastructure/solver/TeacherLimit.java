package com.schoolmanagement.timetable.infrastructure.solver;

import java.util.UUID;

/** Maximum periods per week of a teacher. */
public record TeacherLimit(UUID teacherId, int maxPeriods) {
}
