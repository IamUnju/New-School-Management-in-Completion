package com.schoolmanagement.timetable.infrastructure.solver;

import com.schoolmanagement.timetable.application.port.TimetableProblem;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** A small real school week solved end to end: every lesson placed and no clash. */
class TimetableSolverTest {

    @Test
    void solvesASmallWeekWithoutClashes() throws Exception {
        List<UUID> periods = new ArrayList<>();
        List<TimetableProblem.Slot> slots = new ArrayList<>();
        LocalTime start = LocalTime.of(7, 30);
        for (int i = 0; i < 6; i++) {
            periods.add(UUID.randomUUID());
        }
        for (int day = 1; day <= 5; day++) {
            for (int i = 0; i < 6; i++) {
                LocalTime s = start.plusMinutes(40L * i);
                boolean hasNext = i < 5 && i != 2; // no double across the break after period 3
                slots.add(new TimetableProblem.Slot("S", day, periods.get(i), hasNext ? periods.get(i + 1) : null, s,
                        s.plusMinutes(40), hasNext ? s.plusMinutes(80) : null));
            }
        }
        UUID lab = UUID.randomUUID();
        List<UUID> classes = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        List<UUID> teachers = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        List<TimetableProblem.LessonSpec> lessons = new ArrayList<>();
        int id = 0;
        for (int c = 0; c < classes.size(); c++) {
            // maths 5, english 5, biology 4 (one double, in the lab), history 3, kiswahili 4
            Object[][] subjects = {{5, 0, null, true}, {5, 0, null, false}, {4, 1, "LAB", true}, {3, 0, null, false}, {4, 0, null, false}};
            for (int s = 0; s < subjects.length; s++) {
                UUID classSubject = UUID.randomUUID();
                UUID teacher = teachers.get((c + s) % teachers.size());
                int periodsPerWeek = (int) subjects[s][0];
                int doubles = (int) subjects[s][1];
                for (int d = 0; d < doubles; d++) {
                    lessons.add(new TimetableProblem.LessonSpec("L" + id++, classSubject, classes.get(c), UUID.randomUUID(),
                            teacher, "S", 2, (String) subjects[s][2], (boolean) subjects[s][3]));
                }
                for (int p = 0; p < periodsPerWeek - 2 * doubles; p++) {
                    lessons.add(new TimetableProblem.LessonSpec("L" + id++, classSubject, classes.get(c), UUID.randomUUID(),
                            teacher, "S", 1, (String) subjects[s][2], (boolean) subjects[s][3]));
                }
            }
        }
        TimetableProblem problem = new TimetableProblem(slots, List.of(new TimetableProblem.RoomSpec(lab, "LAB")), lessons,
                Map.of(), List.of());

        TimefoldTimetableSolver solver = new TimefoldTimetableSolver();
        CompletableFuture<TimetableProblem.Result> done = new CompletableFuture<>();
        try {
            solver.solve(UUID.randomUUID(), problem, Duration.ofSeconds(8), score -> { }, done::complete, done::completeExceptionally);
            TimetableProblem.Result result = done.get(60, TimeUnit.SECONDS);
            assertThat(result.feasible()).as("score %s", result.score()).isTrue();
            assertThat(result.placements()).hasSize(lessons.size());

            Map<String, TimetableProblem.LessonSpec> byId = new HashMap<>();
            lessons.forEach(l -> byId.put(l.id(), l));
            Set<String> classSlots = new HashSet<>();
            Set<String> teacherSlots = new HashSet<>();
            for (TimetableProblem.Placement placement : result.placements()) {
                TimetableProblem.LessonSpec lesson = byId.get(placement.lessonId());
                List<UUID> used = placement.nextPeriodId() == null ? List.of(placement.periodId())
                        : List.of(placement.periodId(), placement.nextPeriodId());
                assertThat(used).hasSize(lesson.length());
                if ("LAB".equals(lesson.roomType())) {
                    assertThat(placement.roomId()).isEqualTo(lab);
                }
                for (UUID period : used) {
                    assertThat(classSlots.add(lesson.classId() + "/" + placement.dayOfWeek() + "/" + period)).isTrue();
                    assertThat(teacherSlots.add(lesson.teacherId() + "/" + placement.dayOfWeek() + "/" + period)).isTrue();
                }
            }
        } finally {
            solver.close();
        }
    }
}
