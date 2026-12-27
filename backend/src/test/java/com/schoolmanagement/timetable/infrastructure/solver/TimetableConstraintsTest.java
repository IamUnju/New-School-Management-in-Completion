package com.schoolmanagement.timetable.infrastructure.solver;

import ai.timefold.solver.core.api.score.stream.test.ConstraintVerifier;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Each timetable rule in isolation (Timefold ConstraintVerifier). */
class TimetableConstraintsTest {

    private final ConstraintVerifier<TimetableConstraints, TimetableSolution> verifier =
            ConstraintVerifier.build(new TimetableConstraints(), TimetableSolution.class, Lesson.class);

    private static final UUID P1 = UUID.randomUUID();
    private static final UUID P2 = UUID.randomUUID();
    private static final UUID P6 = UUID.randomUUID();
    private static final Timeslot MON_1 = new Timeslot("S", 1, P1, P2, LocalTime.of(7, 30), LocalTime.of(8, 10), LocalTime.of(8, 50));
    private static final Timeslot MON_2 = new Timeslot("S", 1, P2, null, LocalTime.of(8, 10), LocalTime.of(8, 50), null);
    private static final Timeslot TUE_1 = new Timeslot("S", 2, P1, P2, LocalTime.of(7, 30), LocalTime.of(8, 10), LocalTime.of(8, 50));
    private static final Timeslot MON_AFTERNOON = new Timeslot("S", 1, P6, null, LocalTime.of(13, 0), LocalTime.of(13, 40), null);
    /** Another level's day plan: different period, overlapping time. */
    private static final Timeslot MON_OTHER_PLAN = new Timeslot("P", 1, UUID.randomUUID(), null, LocalTime.of(8, 0), LocalTime.of(8, 30), null);

    private final UUID classA = UUID.randomUUID();
    private final UUID classB = UUID.randomUUID();
    private final UUID teacher1 = UUID.randomUUID();
    private final UUID teacher2 = UUID.randomUUID();
    private final Room lab = Room.of(UUID.randomUUID(), "LAB");
    private int ids;

    private Lesson lesson(UUID classId, UUID teacherId, UUID classSubjectId, Timeslot slot, Room room, int length, boolean heavy) {
        Lesson lesson = new Lesson("L" + ids++, classSubjectId, classId, UUID.randomUUID(), teacherId, length, heavy,
                List.of(MON_1, MON_2, TUE_1, MON_AFTERNOON), List.of(room));
        lesson.setTimeslot(slot);
        lesson.setRoom(room);
        return lesson;
    }

    private Lesson lesson(UUID classId, UUID teacherId, Timeslot slot) {
        return lesson(classId, teacherId, UUID.randomUUID(), slot, Room.NONE, 1, false);
    }

    @Test
    void aClassCannotHaveTwoLessonsAtOnce() {
        verifier.verifyThat(TimetableConstraints::classConflict)
                .given(lesson(classA, teacher1, MON_1), lesson(classA, teacher2, MON_1), lesson(classA, teacher2, MON_2))
                .penalizesBy(1);
    }

    @Test
    void aTeacherCannotTeachTwoClassesAtOnceEvenAcrossDayPlans() {
        verifier.verifyThat(TimetableConstraints::teacherConflict)
                .given(lesson(classA, teacher1, MON_1), lesson(classB, teacher1, MON_OTHER_PLAN))
                .penalizesBy(1);
        verifier.verifyThat(TimetableConstraints::teacherConflict)
                .given(lesson(classA, teacher1, MON_1), lesson(classB, teacher1, TUE_1))
                .hasNoImpact();
    }

    @Test
    void aDoubleLessonBlocksBothPeriods() {
        Lesson practical = lesson(classA, teacher1, UUID.randomUUID(), MON_1, lab, 2, true);
        verifier.verifyThat(TimetableConstraints::teacherConflict)
                .given(practical, lesson(classB, teacher1, MON_2))
                .penalizesBy(1);
    }

    @Test
    void aRoomCannotHostTwoLessonsAtOnce() {
        verifier.verifyThat(TimetableConstraints::roomConflict)
                .given(lesson(classA, teacher1, UUID.randomUUID(), MON_1, lab, 1, false),
                        lesson(classB, teacher2, UUID.randomUUID(), MON_1, lab, 1, false),
                        lesson(classA, teacher1, MON_2), lesson(classB, teacher2, MON_2))
                .penalizesBy(1);
    }

    @Test
    void roomsAreOnlyUsedWhenAvailable() {
        verifier.verifyThat(TimetableConstraints::roomUnavailable)
                .given(lesson(classA, teacher1, UUID.randomUUID(), MON_1, lab, 1, false),
                        new RoomBlock(lab.getRoomId(), 1, 7 * 60 + 30, 8 * 60 + 10))
                .penalizesBy(1);
        verifier.verifyThat(TimetableConstraints::roomUnavailable)
                .given(lesson(classA, teacher1, UUID.randomUUID(), TUE_1, lab, 1, false),
                        new RoomBlock(lab.getRoomId(), 1, 7 * 60 + 30, 8 * 60 + 10))
                .hasNoImpact();
    }

    @Test
    void teachersStayWithinTheirWeeklyMaximum() {
        verifier.verifyThat(TimetableConstraints::teacherWeeklyMaximum)
                .given(lesson(classA, teacher1, MON_1), lesson(classA, teacher1, MON_2), lesson(classB, teacher1, TUE_1),
                        new TeacherLimit(teacher1, 1))
                .penalizesBy(2);
    }

    @Test
    void everyLessonShouldBePlaced() {
        verifier.verifyThat(TimetableConstraints::unassignedLesson)
                .given(lesson(classA, teacher1, MON_1), lesson(classA, teacher1, UUID.randomUUID(), null, Room.NONE, 2, false))
                .penalizesBy(2);
    }

    @Test
    void aSubjectShouldNotBeTaughtTwiceADay() {
        UUID maths = UUID.randomUUID();
        verifier.verifyThat(TimetableConstraints::sameSubjectTwiceADay)
                .given(lesson(classA, teacher1, maths, MON_1, Room.NONE, 1, false),
                        lesson(classA, teacher1, maths, MON_2, Room.NONE, 1, false),
                        lesson(classA, teacher1, maths, TUE_1, Room.NONE, 1, false))
                .penalizesBy(3);
    }

    @Test
    void heavySubjectsBelongInTheMorning() {
        verifier.verifyThat(TimetableConstraints::heavySubjectInAfternoon)
                .given(lesson(classA, teacher1, UUID.randomUUID(), MON_AFTERNOON, Room.NONE, 1, true),
                        lesson(classA, teacher1, UUID.randomUUID(), MON_1, Room.NONE, 1, true),
                        lesson(classB, teacher2, UUID.randomUUID(), MON_AFTERNOON, Room.NONE, 1, false))
                .penalizesBy(1);
    }

    @Test
    void teacherDaysAreBalanced() {
        Lesson[] lessons = new Lesson[8];
        for (int i = 0; i < lessons.length; i++) {
            lessons[i] = lesson(i % 2 == 0 ? classA : classB, teacher1, MON_1);
        }
        verifier.verifyThat(TimetableConstraints::teacherDailyLoad).given((Object[]) lessons).penalizesBy(2);
    }
}
