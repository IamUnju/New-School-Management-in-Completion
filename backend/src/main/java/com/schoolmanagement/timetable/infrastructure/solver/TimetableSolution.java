package com.schoolmanagement.timetable.infrastructure.solver;

import ai.timefold.solver.core.api.domain.solution.PlanningEntityCollectionProperty;
import ai.timefold.solver.core.api.domain.solution.PlanningScore;
import ai.timefold.solver.core.api.domain.solution.PlanningSolution;
import ai.timefold.solver.core.api.domain.solution.ProblemFactCollectionProperty;
import ai.timefold.solver.core.api.score.HardMediumSoftScore;

import java.util.List;

/** Timefold planning solution: hard = clashes, medium = unplaced lessons, soft = quality of the week. */
@PlanningSolution
public class TimetableSolution {

    @ProblemFactCollectionProperty
    private List<Timeslot> timeslots;

    @ProblemFactCollectionProperty
    private List<Room> rooms;

    @ProblemFactCollectionProperty
    private List<TeacherLimit> teacherLimits;

    @ProblemFactCollectionProperty
    private List<RoomBlock> roomBlocks;

    @PlanningEntityCollectionProperty
    private List<Lesson> lessons;

    @PlanningScore
    private HardMediumSoftScore score;

    TimetableSolution() {
    }

    public TimetableSolution(List<Timeslot> timeslots, List<Room> rooms, List<TeacherLimit> teacherLimits,
                             List<RoomBlock> roomBlocks, List<Lesson> lessons) {
        this.timeslots = timeslots;
        this.rooms = rooms;
        this.teacherLimits = teacherLimits;
        this.roomBlocks = roomBlocks;
        this.lessons = lessons;
    }

    public List<Timeslot> getTimeslots() {
        return timeslots;
    }

    public List<Room> getRooms() {
        return rooms;
    }

    public List<TeacherLimit> getTeacherLimits() {
        return teacherLimits;
    }

    public List<RoomBlock> getRoomBlocks() {
        return roomBlocks;
    }

    public List<Lesson> getLessons() {
        return lessons;
    }

    public HardMediumSoftScore getScore() {
        return score;
    }

    public void setScore(HardMediumSoftScore score) {
        this.score = score;
    }
}
