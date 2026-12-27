package com.schoolmanagement.timetable.infrastructure.solver;

import java.util.UUID;

/** A time a room cannot be used (minutes after midnight). */
public record RoomBlock(UUID roomId, int dayOfWeek, int start, int end) {
}
