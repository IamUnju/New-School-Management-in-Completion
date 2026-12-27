package com.schoolmanagement.timetable.application.usecase;

import com.schoolmanagement.academics.AcademicsApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.hr.HrApi;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Names of classes, subjects, teachers and rooms for timetable views (looked up through other modules' APIs). */
@Component
public class TimetableNames {

    private final CoreApi core;
    private final AcademicsApi academics;
    private final HrApi hr;

    TimetableNames(CoreApi core, AcademicsApi academics, HrApi hr) {
        this.core = core;
        this.academics = academics;
        this.hr = hr;
    }

    public record Subject(String code, String name) {
    }

    public record Lookup(Map<UUID, CoreApi.ClassSummary> classes, Map<UUID, Subject> subjects, Map<UUID, String> teachers,
                         Map<UUID, CoreApi.ClassroomSummary> rooms) {

        public String className(UUID id) {
            CoreApi.ClassSummary c = classes.get(id);
            return c == null ? null : c.name();
        }

        public String roomName(UUID id) {
            CoreApi.ClassroomSummary r = id == null ? null : rooms.get(id);
            return r == null ? null : r.name();
        }
    }

    public Lookup forYear(UUID academicYearId, Collection<UUID> teacherIds) {
        Map<UUID, CoreApi.ClassSummary> classes = core.classesOfYear(academicYearId).stream()
                .collect(Collectors.toMap(CoreApi.ClassSummary::id, c -> c));
        Map<UUID, Subject> subjects = new HashMap<>();
        academics.classSubjectsOfYear(academicYearId)
                .forEach(cs -> subjects.putIfAbsent(cs.subjectId(), new Subject(cs.subjectCode(), cs.subjectName())));
        Map<UUID, String> teachers = hr.findEmployees(teacherIds).stream()
                .collect(Collectors.toMap(HrApi.EmployeeSummary::id, HrApi.EmployeeSummary::fullName));
        Map<UUID, CoreApi.ClassroomSummary> rooms = core.classrooms().stream()
                .collect(Collectors.toMap(CoreApi.ClassroomSummary::id, r -> r));
        return new Lookup(classes, subjects, teachers, rooms);
    }
}
