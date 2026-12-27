package com.schoolmanagement.timetable.application.usecase;

import com.schoolmanagement.academics.AcademicsApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.timetable.application.dto.request.EntryRequest;
import com.schoolmanagement.timetable.application.dto.request.MoveEntryRequest;
import com.schoolmanagement.timetable.application.dto.response.TimetableGridResponse;
import com.schoolmanagement.timetable.domain.model.Period;
import com.schoolmanagement.timetable.domain.model.TimetableEntry;
import com.schoolmanagement.timetable.domain.model.TimetableVersion;
import com.schoolmanagement.timetable.domain.repository.PeriodRepository;
import com.schoolmanagement.timetable.domain.repository.RoomAvailabilityRepository;
import com.schoolmanagement.timetable.domain.repository.TimetableEntryRepository;
import com.schoolmanagement.timetable.domain.repository.TimetableVersionRepository;
import com.schoolmanagement.timetable.domain.service.ClashDetector;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manual changes to a DRAFT timetable. Every change is checked with the same hard rules as the solver: the class,
 * the teacher and the room are free at that time, the room is available, and the period is a teaching period of
 * the class's day plan. Edits of one version are serialised with a row lock on the version.
 */
@Service
public class EditTimetableUseCase {

    private final TimetableVersionRepository versions;
    private final TimetableEntryRepository entries;
    private final PeriodRepository periods;
    private final RoomAvailabilityRepository availability;
    private final TimetableViewUseCase views;
    private final CoreApi core;
    private final AcademicsApi academics;
    private final HrApi hr;

    public EditTimetableUseCase(TimetableVersionRepository versions, TimetableEntryRepository entries, PeriodRepository periods,
                                RoomAvailabilityRepository availability, TimetableViewUseCase views, CoreApi core,
                                AcademicsApi academics, HrApi hr) {
        this.versions = versions;
        this.entries = entries;
        this.periods = periods;
        this.availability = availability;
        this.views = views;
        this.core = core;
        this.academics = academics;
        this.hr = hr;
    }

    @Transactional
    public TimetableGridResponse move(UUID entryId, MoveEntryRequest request) {
        TimetableEntry entry = entries.findOne(TenantContext.requireSchoolId(), entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Timetable entry", entryId));
        TimetableVersion version = lockDraft(entry.getVersion().getId());
        UUID teacherId = request.teacherId() == null ? entry.getTeacherId() : request.teacherId();
        Period period = check(version, entry.getId(), entry.getClassId(), teacherId, request.classroomId(),
                request.dayOfWeek(), request.periodId());
        entry.move(request.dayOfWeek(), period, request.classroomId(), request.teacherId());
        entries.flush();
        return views.build(version, TimetableViewUseCase.View.CLASS, entry.getClassId());
    }

    @Transactional
    public TimetableGridResponse add(UUID versionId, EntryRequest request) {
        TimetableVersion version = lockDraft(versionId);
        boolean taught = academics.classSubjectsOfYear(version.getAcademicYearId()).stream()
                .anyMatch(cs -> cs.classId().equals(request.classId()) && cs.subjectId().equals(request.subjectId()));
        if (!taught) {
            throw new BusinessRuleViolationException("SUBJECT_NOT_IN_CLASS", "This subject is not taught in the class.");
        }
        Period period = check(version, null, request.classId(), request.teacherId(), request.classroomId(),
                request.dayOfWeek(), request.periodId());
        entries.save(new TimetableEntry(version, request.classId(), request.subjectId(), request.teacherId(),
                request.classroomId(), period, request.dayOfWeek()));
        entries.flush();
        return views.build(version, TimetableViewUseCase.View.CLASS, request.classId());
    }

    @Transactional
    public void delete(UUID entryId) {
        TimetableEntry entry = entries.findOne(TenantContext.requireSchoolId(), entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Timetable entry", entryId));
        lockDraft(entry.getVersion().getId());
        entries.delete(entry);
    }

    private TimetableVersion lockDraft(UUID versionId) {
        TimetableVersion version = versions.lockById(versionId).orElseThrow(() -> new ResourceNotFoundException("Timetable", versionId));
        version.requireDraft();
        return version;
    }

    /** Applies the hard rules; returns the period when everything is free. */
    private Period check(TimetableVersion version, UUID entryId, UUID classId, UUID teacherId, UUID classroomId, int day,
                         UUID periodId) {
        Period period = periods.findById(periodId).orElseThrow(() -> new ResourceNotFoundException("Period", periodId));
        if (period.isBreakPeriod()) {
            throw new BusinessRuleViolationException("PERIOD_IS_BREAK", period.getName() + " is a break.");
        }
        if (day < 1 || day > 7) {
            throw new BusinessRuleViolationException("DAY_OF_WEEK", "Choose a day from Monday to Sunday.");
        }
        CoreApi.ClassSummary schoolClass = core.findClass(classId).orElseThrow(() -> new ResourceNotFoundException("Class", classId));
        if (!schoolClass.academicYearId().equals(version.getAcademicYearId())) {
            throw new BusinessRuleViolationException("CLASS_OTHER_YEAR", "The class belongs to another academic year.");
        }
        UUID levelId = core.findGradeLevel(schoolClass.gradeLevelId()).map(CoreApi.GradeLevelSummary::levelId).orElse(null);
        String plan = new DayPlans(periods.findAllOrdered()).planFor(levelId).orElse(null);
        if (!DayPlans.key(period.getLevelId()).equals(plan)) {
            throw new BusinessRuleViolationException("PERIOD_OTHER_PLAN", period.getName() + " is not part of " + schoolClass.name() + "'s day.");
        }
        HrApi.EmployeeSummary teacher = hr.findEmployee(teacherId).orElseThrow(() -> new ResourceNotFoundException("Employee", teacherId));
        if (!teacher.teacher() || !teacher.active()) {
            throw new BusinessRuleViolationException("NOT_A_TEACHER", teacher.fullName() + " is not an active teacher.");
        }
        if (classroomId != null) {
            core.classrooms().stream().filter(r -> r.id().equals(classroomId)).findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Classroom", classroomId));
            boolean blocked = availability.findForSchool(TenantContext.requireSchoolId(), classroomId).stream()
                    .anyMatch(a -> !a.isAvailable() && a.getDayOfWeek() == day && a.getPeriod().overlaps(period));
            if (blocked) {
                throw new BusinessRuleViolationException("ROOM_UNAVAILABLE", "The room is not available at that time.");
            }
        }
        List<ClashDetector.Occupancy> placed = entries.findForVersion(TenantContext.requireSchoolId(), version.getId()).stream()
                .map(e -> new ClashDetector.Occupancy(e.getId(), e.getClassId(), e.getTeacherId(), e.getClassroomId(),
                        e.getDayOfWeek(), e.getPeriod().getStartTime(), e.getPeriod().getEndTime()))
                .toList();
        List<ClashDetector.Clash> clashes = ClashDetector.clashes(new ClashDetector.Occupancy(entryId, classId, teacherId,
                classroomId, day, period.getStartTime(), period.getEndTime()), placed);
        if (!clashes.isEmpty()) {
            String reasons = clashes.stream().map(c -> switch (c.kind()) {
                case CLASS -> "the class already has a lesson";
                case TEACHER -> "the teacher is already teaching";
                case ROOM -> "the room is already in use";
            }).distinct().collect(Collectors.joining("; "));
            throw new BusinessRuleViolationException("TIMETABLE_CLASH", "Clash at that time: " + reasons + ".");
        }
        return period;
    }
}
