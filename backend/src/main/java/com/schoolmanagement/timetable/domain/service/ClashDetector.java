package com.schoolmanagement.timetable.domain.service;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Hard timetable rules on placed lessons: a class, a teacher and a room can each be in only one place at a time.
 * Times are compared (not period ids) so levels with different day plans are checked correctly.
 */
public final class ClashDetector {

    public enum Kind {
        CLASS,
        TEACHER,
        ROOM
    }

    /** One occupied period. {@code id} identifies the entry so it is not compared with itself. */
    public record Occupancy(UUID id, UUID classId, UUID teacherId, UUID roomId, int dayOfWeek, LocalTime start, LocalTime end) {

        boolean overlaps(Occupancy other) {
            return dayOfWeek == other.dayOfWeek && start.isBefore(other.end) && other.start.isBefore(end);
        }
    }

    public record Clash(Kind kind, Occupancy with) {
    }

    private ClashDetector() {
    }

    public static List<Clash> clashes(Occupancy candidate, Collection<Occupancy> placed) {
        List<Clash> found = new ArrayList<>();
        for (Occupancy other : placed) {
            if (Objects.equals(other.id(), candidate.id()) || !candidate.overlaps(other)) {
                continue;
            }
            if (candidate.classId().equals(other.classId())) {
                found.add(new Clash(Kind.CLASS, other));
            }
            if (candidate.teacherId().equals(other.teacherId())) {
                found.add(new Clash(Kind.TEACHER, other));
            }
            if (candidate.roomId() != null && candidate.roomId().equals(other.roomId())) {
                found.add(new Clash(Kind.ROOM, other));
            }
        }
        return found;
    }
}
