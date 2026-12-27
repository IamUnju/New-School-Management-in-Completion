package com.schoolmanagement.timetable.application.usecase;

import com.schoolmanagement.academics.AcademicsApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.timetable.application.port.TimetableProblem;
import com.schoolmanagement.timetable.domain.model.Period;
import com.schoolmanagement.timetable.domain.repository.PeriodRepository;
import com.schoolmanagement.timetable.domain.repository.RoomAvailabilityRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Turns the school's data into a timetable problem: one lesson per period of every active class subject
 * (double periods become lessons of length 2), the teacher from the teacher assignments, the class's day plan,
 * rooms of the required type, room unavailability and teachers' weekly maximum.
 */
@Component
public class TimetableProblemBuilder {

    private final AcademicsApi academics;
    private final CoreApi core;
    private final HrApi hr;
    private final PeriodRepository periods;
    private final RoomAvailabilityRepository availability;

    public TimetableProblemBuilder(AcademicsApi academics, CoreApi core, HrApi hr, PeriodRepository periods,
                                   RoomAvailabilityRepository availability) {
        this.academics = academics;
        this.core = core;
        this.hr = hr;
        this.periods = periods;
        this.availability = availability;
    }

    /** The problem plus what each lesson is, and what could not be included. */
    public record Built(TimetableProblem problem, Map<String, TimetableProblem.LessonSpec> lessons, List<String> warnings) {
    }

    @Transactional(readOnly = true)
    public Built build(UUID academicYearId, UUID termId) {
        DayPlans plans = new DayPlans(periods.findAllOrdered());
        if (plans.isEmpty()) {
            throw new BusinessRuleViolationException("NO_PERIODS", "Define the periods of the school day first.");
        }
        Map<UUID, CoreApi.ClassSummary> classes = core.classesOfYear(academicYearId).stream()
                .filter(c -> "ACTIVE".equals(c.status()))
                .collect(Collectors.toMap(CoreApi.ClassSummary::id, c -> c));
        Map<UUID, UUID> levelOfGrade = core.gradeLevelsInOrder().stream()
                .collect(Collectors.toMap(CoreApi.GradeLevelSummary::id, CoreApi.GradeLevelSummary::levelId));
        Map<UUID, UUID> teachers = academics.teachersOfClassSubjects(academicYearId, termId);
        Map<UUID, HrApi.EmployeeSummary> staff = hr.findEmployees(Set.copyOf(teachers.values())).stream()
                .collect(Collectors.toMap(HrApi.EmployeeSummary::id, e -> e));
        List<CoreApi.ClassroomSummary> rooms = core.classrooms();
        Set<String> roomTypes = rooms.stream().map(CoreApi.ClassroomSummary::roomType).collect(Collectors.toSet());

        List<String> warnings = new ArrayList<>();
        Set<String> usedPlans = new java.util.HashSet<>();
        Map<String, TimetableProblem.LessonSpec> lessons = new java.util.LinkedHashMap<>();
        for (AcademicsApi.ClassSubjectSummary cs : academics.classSubjectsOfYear(academicYearId)) {
            CoreApi.ClassSummary schoolClass = classes.get(cs.classId());
            if (!cs.active() || schoolClass == null) {
                continue;
            }
            UUID teacherId = teachers.get(cs.id());
            HrApi.EmployeeSummary teacher = teacherId == null ? null : staff.get(teacherId);
            if (teacher == null || !teacher.active()) {
                warnings.add(schoolClass.name() + " " + cs.subjectName() + ": no active teacher assigned");
                continue;
            }
            Optional<String> plan = plans.planFor(levelOfGrade.get(schoolClass.gradeLevelId()));
            if (plan.isEmpty()) {
                warnings.add(schoolClass.name() + ": no periods for its education level");
                continue;
            }
            usedPlans.add(plan.get());
            String roomType = cs.requiresRoomType();
            if (roomType != null && !roomTypes.contains(roomType)) {
                warnings.add(schoolClass.name() + " " + cs.subjectName() + ": no " + roomType + " room, taught in its classroom");
                roomType = null;
            }
            int index = 0;
            for (int i = 0; i < cs.doublePeriods(); i++) {
                String id = cs.id() + "#" + index++;
                lessons.put(id, new TimetableProblem.LessonSpec(id, cs.id(), cs.classId(), cs.subjectId(), teacherId,
                        plan.get(), 2, roomType, cs.heavy()));
            }
            for (int i = 0; i < cs.periodsPerWeek() - 2 * cs.doublePeriods(); i++) {
                String id = cs.id() + "#" + index++;
                lessons.put(id, new TimetableProblem.LessonSpec(id, cs.id(), cs.classId(), cs.subjectId(), teacherId,
                        plan.get(), 1, roomType, cs.heavy()));
            }
        }

        List<TimetableProblem.Slot> slots = new ArrayList<>();
        for (String plan : usedPlans) {
            for (Period period : plans.periods(plan)) {
                if (period.isBreakPeriod()) {
                    continue;
                }
                Optional<Period> next = plans.next(period);
                for (int day : DayPlans.SCHOOL_DAYS) {
                    slots.add(new TimetableProblem.Slot(plan, day, period.getId(), next.map(Period::getId).orElse(null),
                            period.getStartTime(), period.getEndTime(), next.map(Period::getEndTime).orElse(null)));
                }
            }
        }
        Map<UUID, Integer> limits = new HashMap<>();
        staff.values().stream().filter(e -> e.maxPeriodsPerWeek() != null).forEach(e -> limits.put(e.id(), e.maxPeriodsPerWeek()));
        List<TimetableProblem.RoomBlock> blocks = availability.findForSchool(TenantContext.requireSchoolId(), null).stream()
                .filter(a -> !a.isAvailable())
                .map(a -> new TimetableProblem.RoomBlock(a.getClassroomId(), a.getDayOfWeek(), a.getPeriod().getStartTime(),
                        a.getPeriod().getEndTime()))
                .toList();
        List<TimetableProblem.RoomSpec> roomSpecs = rooms.stream()
                .map(r -> new TimetableProblem.RoomSpec(r.id(), r.roomType())).toList();
        return new Built(new TimetableProblem(slots, roomSpecs, List.copyOf(lessons.values()), limits, blocks), lessons, warnings);
    }

}
