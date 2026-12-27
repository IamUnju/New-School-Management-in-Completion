package com.schoolmanagement.timetable.infrastructure.solver;

import ai.timefold.solver.core.api.domain.common.PlanningId;

import java.time.LocalTime;
import java.util.UUID;

/** A teaching period on a day. A double lesson starting here also uses the next period (until {@code doubleEnd}). */
public class Timeslot {

    @PlanningId
    private String id;
    private String periodSet;
    private int dayOfWeek;
    private UUID periodId;
    private UUID nextPeriodId;
    private int start;
    private int end;
    private int doubleEnd;

    Timeslot() {
    }

    public Timeslot(String periodSet, int dayOfWeek, UUID periodId, UUID nextPeriodId, LocalTime start, LocalTime end,
                    LocalTime doubleEnd) {
        this.id = dayOfWeek + ":" + periodId;
        this.periodSet = periodSet;
        this.dayOfWeek = dayOfWeek;
        this.periodId = periodId;
        this.nextPeriodId = nextPeriodId;
        this.start = start.toSecondOfDay() / 60;
        this.end = end.toSecondOfDay() / 60;
        this.doubleEnd = doubleEnd == null ? -1 : doubleEnd.toSecondOfDay() / 60;
    }

    public String getId() {
        return id;
    }

    public String getPeriodSet() {
        return periodSet;
    }

    public int getDayOfWeek() {
        return dayOfWeek;
    }

    public UUID getPeriodId() {
        return periodId;
    }

    public UUID getNextPeriodId() {
        return nextPeriodId;
    }

    /** Minutes after midnight. */
    public int getStart() {
        return start;
    }

    public int getEnd() {
        return end;
    }

    public boolean allowsDouble() {
        return doubleEnd > 0;
    }

    public int getDoubleEnd() {
        return doubleEnd;
    }

    @Override
    public String toString() {
        return id;
    }
}
