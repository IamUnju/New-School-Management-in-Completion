package com.schoolmanagement.timetable.infrastructure.solver;

import ai.timefold.solver.core.api.score.HardMediumSoftScore;
import ai.timefold.solver.core.api.score.stream.Constraint;
import ai.timefold.solver.core.api.score.stream.ConstraintCollectors;
import ai.timefold.solver.core.api.score.stream.ConstraintFactory;
import ai.timefold.solver.core.api.score.stream.ConstraintProvider;
import ai.timefold.solver.core.api.score.stream.Joiners;
import ai.timefold.solver.core.api.score.stream.bi.BiConstraintStream;

/**
 * Timetable rules.
 * <ul>
 *   <li>Hard: no class, teacher or room in two places at once; rooms only when available; teachers within their
 *       weekly maximum. (Room types and the class's day plan are guaranteed by each lesson's value ranges.)</li>
 *   <li>Medium: every lesson placed (exact periods per week).</li>
 *   <li>Soft: a subject at most once a day per class, heavy subjects in the morning, balanced teacher days.</li>
 * </ul>
 */
public class TimetableConstraints implements ConstraintProvider {

    /** Lunch time: heavy subjects (mathematics, sciences) should start before this (minutes after midnight). */
    static final int AFTERNOON = 12 * 60;
    /** Periods a teacher can comfortably teach in one day before the load counts against the timetable. */
    static final int COMFORTABLE_DAILY_PERIODS = 6;

    @Override
    public Constraint[] defineConstraints(ConstraintFactory factory) {
        return new Constraint[]{
                classConflict(factory),
                teacherConflict(factory),
                roomConflict(factory),
                roomUnavailable(factory),
                teacherWeeklyMaximum(factory),
                unassignedLesson(factory),
                sameSubjectTwiceADay(factory),
                heavySubjectInAfternoon(factory),
                teacherDailyLoad(factory),
        };
    }

    private static BiConstraintStream<Lesson, Lesson> overlappingPairs(ConstraintFactory factory) {
        return factory.forEach(Lesson.class).filter(Lesson::isAssigned)
                .join(factory.forEach(Lesson.class).filter(Lesson::isAssigned),
                        Joiners.lessThan(Lesson::getId),
                        Joiners.equal(Lesson::getDay),
                        Joiners.overlapping(Lesson::getStart, Lesson::getEnd));
    }

    Constraint classConflict(ConstraintFactory factory) {
        return overlappingPairs(factory)
                .filter((a, b) -> a.getClassId().equals(b.getClassId()))
                .penalize(HardMediumSoftScore.ONE_HARD)
                .asConstraint("Class conflict");
    }

    Constraint teacherConflict(ConstraintFactory factory) {
        return overlappingPairs(factory)
                .filter((a, b) -> a.getTeacherId().equals(b.getTeacherId()))
                .penalize(HardMediumSoftScore.ONE_HARD)
                .asConstraint("Teacher conflict");
    }

    Constraint roomConflict(ConstraintFactory factory) {
        return overlappingPairs(factory)
                .filter((a, b) -> a.getRoomId() != null && a.getRoomId().equals(b.getRoomId()))
                .penalize(HardMediumSoftScore.ONE_HARD)
                .asConstraint("Room conflict");
    }

    Constraint roomUnavailable(ConstraintFactory factory) {
        return factory.forEach(Lesson.class).filter(l -> l.isAssigned() && l.getRoomId() != null)
                .join(RoomBlock.class,
                        Joiners.equal(Lesson::getRoomId, RoomBlock::roomId),
                        Joiners.equal(Lesson::getDay, RoomBlock::dayOfWeek),
                        Joiners.overlapping(Lesson::getStart, Lesson::getEnd, RoomBlock::start, RoomBlock::end))
                .penalize(HardMediumSoftScore.ONE_HARD)
                .asConstraint("Room unavailable");
    }

    Constraint teacherWeeklyMaximum(ConstraintFactory factory) {
        return factory.forEach(Lesson.class).filter(Lesson::isAssigned)
                .groupBy(Lesson::getTeacherId, ConstraintCollectors.sum(Lesson::getLength))
                .join(TeacherLimit.class, Joiners.equal((teacher, periods) -> teacher, TeacherLimit::teacherId))
                .filter((teacher, periods, limit) -> periods > limit.maxPeriods())
                .penalize(HardMediumSoftScore.ONE_HARD, (teacher, periods, limit) -> periods - limit.maxPeriods())
                .asConstraint("Teacher weekly maximum");
    }

    Constraint unassignedLesson(ConstraintFactory factory) {
        return factory.forEachIncludingUnassigned(Lesson.class).filter(l -> !l.isAssigned())
                .penalize(HardMediumSoftScore.ONE_MEDIUM, Lesson::getLength)
                .asConstraint("Unassigned lesson");
    }

    Constraint sameSubjectTwiceADay(ConstraintFactory factory) {
        return factory.forEach(Lesson.class).filter(Lesson::isAssigned)
                .join(factory.forEach(Lesson.class).filter(Lesson::isAssigned),
                        Joiners.lessThan(Lesson::getId),
                        Joiners.equal(Lesson::getClassSubjectId),
                        Joiners.equal(Lesson::getDay))
                .penalize(HardMediumSoftScore.ONE_SOFT, (a, b) -> 3)
                .asConstraint("Same subject twice a day");
    }

    Constraint heavySubjectInAfternoon(ConstraintFactory factory) {
        return factory.forEach(Lesson.class)
                .filter(l -> l.isAssigned() && l.isHeavy() && l.getStart() >= AFTERNOON)
                .penalize(HardMediumSoftScore.ONE_SOFT, Lesson::getLength)
                .asConstraint("Heavy subject in the afternoon");
    }

    Constraint teacherDailyLoad(ConstraintFactory factory) {
        return factory.forEach(Lesson.class).filter(Lesson::isAssigned)
                .groupBy(Lesson::getTeacherId, Lesson::getDay, ConstraintCollectors.sum(Lesson::getLength))
                .filter((teacher, day, periods) -> periods > COMFORTABLE_DAILY_PERIODS)
                .penalize(HardMediumSoftScore.ONE_SOFT, (teacher, day, periods) -> periods - COMFORTABLE_DAILY_PERIODS)
                .asConstraint("Teacher daily load");
    }
}
