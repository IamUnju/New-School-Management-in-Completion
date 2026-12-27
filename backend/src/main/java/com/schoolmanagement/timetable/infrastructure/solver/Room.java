package com.schoolmanagement.timetable.infrastructure.solver;

import ai.timefold.solver.core.api.domain.common.PlanningId;

import java.util.UUID;

/** A classroom, or {@link #NONE} for lessons that are taught in the class's own room. */
public class Room {

    public static final Room NONE = new Room("none", null, null);

    @PlanningId
    private String id;
    private UUID roomId;
    private String roomType;

    Room() {
    }

    public Room(String id, UUID roomId, String roomType) {
        this.id = id;
        this.roomId = roomId;
        this.roomType = roomType;
    }

    public static Room of(UUID roomId, String roomType) {
        return new Room(roomId.toString(), roomId, roomType);
    }

    public String getId() {
        return id;
    }

    public UUID getRoomId() {
        return roomId;
    }

    public String getRoomType() {
        return roomType;
    }

    public boolean isReal() {
        return roomId != null;
    }

    @Override
    public String toString() {
        return id;
    }
}
