package com.schoolmanagement.timetable.domain;

import com.schoolmanagement.timetable.domain.service.ClashDetector;
import com.schoolmanagement.timetable.domain.service.ClashDetector.Kind;
import com.schoolmanagement.timetable.domain.service.ClashDetector.Occupancy;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ClashDetectorTest {

    private final UUID classA = UUID.randomUUID();
    private final UUID classB = UUID.randomUUID();
    private final UUID teacher = UUID.randomUUID();
    private final UUID otherTeacher = UUID.randomUUID();
    private final UUID lab = UUID.randomUUID();

    private Occupancy at(UUID id, UUID classId, UUID teacherId, UUID room, int day, int hour, int minute, int length) {
        LocalTime start = LocalTime.of(hour, minute);
        return new Occupancy(id, classId, teacherId, room, day, start, start.plusMinutes(length));
    }

    @Test
    void detectsClassTeacherAndRoomClashesByTime() {
        Occupancy existing = at(UUID.randomUUID(), classA, teacher, lab, 1, 8, 0, 40);
        List<ClashDetector.Clash> clashes = ClashDetector.clashes(at(null, classA, teacher, lab, 1, 8, 20, 40), List.of(existing));
        assertThat(clashes).extracting(ClashDetector.Clash::kind).containsExactlyInAnyOrder(Kind.CLASS, Kind.TEACHER, Kind.ROOM);
    }

    @Test
    void touchingPeriodsOtherDaysAndTheEntryItselfDoNotClash() {
        UUID id = UUID.randomUUID();
        Occupancy existing = at(id, classA, teacher, lab, 1, 8, 0, 40);
        assertThat(ClashDetector.clashes(at(null, classA, teacher, lab, 1, 8, 40, 40), List.of(existing))).isEmpty();
        assertThat(ClashDetector.clashes(at(null, classA, teacher, lab, 2, 8, 0, 40), List.of(existing))).isEmpty();
        assertThat(ClashDetector.clashes(at(id, classA, teacher, lab, 1, 8, 0, 40), List.of(existing))).isEmpty();
        assertThat(ClashDetector.clashes(at(null, classB, otherTeacher, null, 1, 8, 0, 40), List.of(existing))).isEmpty();
    }
}
