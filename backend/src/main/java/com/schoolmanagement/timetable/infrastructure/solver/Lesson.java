package com.schoolmanagement.timetable.infrastructure.solver;

import ai.timefold.solver.core.api.domain.common.PlanningId;
import ai.timefold.solver.core.api.domain.entity.PlanningEntity;
import ai.timefold.solver.core.api.domain.valuerange.ValueRangeProvider;
import ai.timefold.solver.core.api.domain.variable.PlanningVariable;

import java.util.List;
import java.util.UUID;

/**
 * One lesson of a class subject (a double lesson has length 2). The solver chooses its timeslot (possibly none,
 * which is penalised) and, when the subject needs a special room, the room.
 */
@PlanningEntity
public class Lesson {

    @PlanningId
    private String id;
    private UUID classSubjectId;
    private UUID classId;
    private UUID subjectId;
    private UUID teacherId;
    private int length;
    private boolean heavy;
    private List<Timeslot> possibleTimeslots;
    private List<Room> possibleRooms;

    @PlanningVariable(valueRangeProviderRefs = "timeslots", allowsUnassigned = true)
    private Timeslot timeslot;

    @PlanningVariable(valueRangeProviderRefs = "rooms")
    private Room room;

    Lesson() {
    }

    public Lesson(String id, UUID classSubjectId, UUID classId, UUID subjectId, UUID teacherId, int length, boolean heavy,
                  List<Timeslot> possibleTimeslots, List<Room> possibleRooms) {
        this.id = id;
        this.classSubjectId = classSubjectId;
        this.classId = classId;
        this.subjectId = subjectId;
        this.teacherId = teacherId;
        this.length = length;
        this.heavy = heavy;
        this.possibleTimeslots = possibleTimeslots;
        this.possibleRooms = possibleRooms;
        this.room = possibleRooms.size() == 1 ? possibleRooms.getFirst() : null;
    }

    @ValueRangeProvider(id = "timeslots")
    public List<Timeslot> getPossibleTimeslots() {
        return possibleTimeslots;
    }

    @ValueRangeProvider(id = "rooms")
    public List<Room> getPossibleRooms() {
        return possibleRooms;
    }

    public String getId() {
        return id;
    }

    public UUID getClassSubjectId() {
        return classSubjectId;
    }

    public UUID getClassId() {
        return classId;
    }

    public UUID getSubjectId() {
        return subjectId;
    }

    public UUID getTeacherId() {
        return teacherId;
    }

    public int getLength() {
        return length;
    }

    public boolean isHeavy() {
        return heavy;
    }

    public Timeslot getTimeslot() {
        return timeslot;
    }

    public void setTimeslot(Timeslot timeslot) {
        this.timeslot = timeslot;
    }

    public Room getRoom() {
        return room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }

    public boolean isAssigned() {
        return timeslot != null;
    }

    /** 0 when unassigned. */
    public int getDay() {
        return timeslot == null ? 0 : timeslot.getDayOfWeek();
    }

    /** Minutes after midnight; a double lesson ends with its second period. */
    public int getStart() {
        return timeslot == null ? 0 : timeslot.getStart();
    }

    public int getEnd() {
        if (timeslot == null) {
            return 0;
        }
        return length == 2 && timeslot.allowsDouble() ? timeslot.getDoubleEnd() : timeslot.getEnd();
    }

    /** The real room id, or null (own classroom). */
    public UUID getRoomId() {
        return room == null ? null : room.getRoomId();
    }

    @Override
    public String toString() {
        return id + "@" + timeslot;
    }
}
