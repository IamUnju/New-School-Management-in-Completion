package com.schoolmanagement.timetable.application.dto.response;

import java.util.List;
import java.util.UUID;

public record RoomAvailabilityResponse(UUID classroomId, List<Slot> unavailable) {

    public record Slot(int dayOfWeek, UUID periodId) {
    }
}
