package com.schoolmanagement.timetable.application.port;

import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A solver-independent description of what to schedule.
 *
 * @param slots         teaching periods per day; {@code periodSet} groups slots of one day plan (school-wide or a level)
 * @param rooms         classrooms with their type (LAB, COMPUTER_LAB ...)
 * @param lessons       one entry per lesson to place (a double lesson has length 2)
 * @param teacherLimits maximum periods per week per teacher (teachers without a limit are absent)
 * @param roomBlocks    times a room is not available
 */
public record TimetableProblem(List<Slot> slots, List<RoomSpec> rooms, List<LessonSpec> lessons,
                               Map<UUID, Integer> teacherLimits, List<RoomBlock> roomBlocks) {

    /** {@code nextPeriodId}/{@code doubleEnd} are set when the following period continues without a break. */
    public record Slot(String periodSet, int dayOfWeek, UUID periodId, UUID nextPeriodId, LocalTime start, LocalTime end,
                       LocalTime doubleEnd) {
    }

    public record RoomSpec(UUID roomId, String roomType) {
    }

    public record LessonSpec(String id, UUID classSubjectId, UUID classId, UUID subjectId, UUID teacherId,
                             String periodSet, int length, String roomType, boolean heavy) {
    }

    public record RoomBlock(UUID roomId, int dayOfWeek, LocalTime start, LocalTime end) {
    }

    /** Where a lesson was placed; {@code roomId} is null when the lesson needs no special room. */
    public record Placement(String lessonId, int dayOfWeek, UUID periodId, UUID nextPeriodId, UUID roomId) {
    }

    public record Result(List<Placement> placements, String score, boolean feasible) {
    }
}
