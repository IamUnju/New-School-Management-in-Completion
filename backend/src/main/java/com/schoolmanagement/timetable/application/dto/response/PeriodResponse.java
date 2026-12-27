package com.schoolmanagement.timetable.application.dto.response;

import java.time.LocalTime;
import java.util.UUID;

public record PeriodResponse(UUID id, UUID levelId, String name, int sequenceNumber, LocalTime startTime,
                             LocalTime endTime, boolean breakPeriod) {
}
