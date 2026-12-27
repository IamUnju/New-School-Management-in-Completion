package com.schoolmanagement.timetable.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.students.StudentsApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.timetable.application.dto.response.TimetableGridResponse;
import com.schoolmanagement.timetable.application.port.TimetablePdfPort;
import com.schoolmanagement.timetable.domain.model.Period;
import com.schoolmanagement.timetable.domain.model.TimetableEntry;
import com.schoolmanagement.timetable.domain.model.TimetableVersion;
import com.schoolmanagement.timetable.domain.repository.PeriodRepository;
import com.schoolmanagement.timetable.domain.repository.TimetableEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Weekly grids per class, teacher or room, their PDFs, and "my timetable" for a signed-in teacher. */
@Service
public class TimetableViewUseCase {

    public enum View {
        CLASS,
        TEACHER,
        ROOM
    }

    private final ManageVersionsUseCase versions;
    private final TimetableEntryRepository entries;
    private final PeriodRepository periods;
    private final TimetableNames names;
    private final TimetablePdfPort pdf;
    private final CoreApi core;
    private final HrApi hr;
    private final StudentsApi students;

    public TimetableViewUseCase(ManageVersionsUseCase versions, TimetableEntryRepository entries, PeriodRepository periods,
                                TimetableNames names, TimetablePdfPort pdf, CoreApi core, HrApi hr, StudentsApi students) {
        this.students = students;
        this.versions = versions;
        this.entries = entries;
        this.periods = periods;
        this.names = names;
        this.pdf = pdf;
        this.core = core;
        this.hr = hr;
    }

    @Transactional(readOnly = true)
    public TimetableGridResponse grid(UUID versionId, View view, UUID targetId) {
        return build(versions.require(versionId), view, targetId);
    }

    @Transactional(readOnly = true)
    public byte[] pdf(UUID versionId, View view, UUID targetId) {
        TimetableGridResponse grid = grid(versionId, view, targetId);
        String school = core.findSchool(TenantContext.requireSchoolId()).map(CoreApi.SchoolSummary::name).orElse("");
        return pdf.render(school, grid);
    }

    /** The signed-in teacher's published timetable for the current term. */
    @Transactional(readOnly = true)
    public TimetableGridResponse mine() {
        HrApi.EmployeeSummary me = hr.findByUserId(CurrentUser.userId())
                .orElseThrow(() -> new BusinessRuleViolationException("NOT_STAFF", "Your account is not linked to a staff record."));
        CoreApi.AcademicYearSummary year = core.currentAcademicYear()
                .orElseThrow(() -> new BusinessRuleViolationException("NO_CURRENT_YEAR", "There is no current academic year."));
        return build(publishedOfCurrentTerm(year), View.TEACHER, me.id());
    }

    /**
     * The published timetable of the class a student is enrolled in this year (parent and student portals). Ownership
     * of the student is checked by the caller.
     */
    @Transactional(readOnly = true)
    public TimetableGridResponse ofStudent(UUID studentId) {
        CoreApi.AcademicYearSummary year = core.currentAcademicYear()
                .orElseThrow(() -> new BusinessRuleViolationException("NO_CURRENT_YEAR", "There is no current academic year."));
        UUID classId = students.findEnrollment(studentId, year.id()).filter(e -> "ACTIVE".equals(e.status()))
                .map(StudentsApi.EnrollmentSummary::classId)
                .orElseThrow(() -> new BusinessRuleViolationException("NOT_ENROLLED", "The student is not enrolled this year."));
        return build(publishedOfCurrentTerm(year), View.CLASS, classId);
    }

    private TimetableVersion publishedOfCurrentTerm(CoreApi.AcademicYearSummary year) {
        UUID term = core.activeTerm().filter(t -> t.academicYearId().equals(year.id())).map(CoreApi.TermSummary::id).orElse(null);
        return versions.published(year.id(), term).or(() -> versions.published(year.id(), null))
                .orElseThrow(() -> new ResourceNotFoundException("No timetable has been published for this term yet."));
    }

    TimetableGridResponse build(TimetableVersion version, View view, UUID targetId) {
        List<TimetableEntry> all = entries.findForVersion(TenantContext.requireSchoolId(), version.getId());
        Predicate<TimetableEntry> filter = switch (view) {
            case CLASS -> e -> e.getClassId().equals(targetId);
            case TEACHER -> e -> e.getTeacherId().equals(targetId);
            case ROOM -> e -> targetId.equals(e.getClassroomId());
        };
        List<TimetableEntry> shown = all.stream().filter(filter).toList();
        TimetableNames.Lookup lookup = names.forYear(version.getAcademicYearId(),
                shown.stream().map(TimetableEntry::getTeacherId).collect(Collectors.toSet()));
        String title = switch (view) {
            case CLASS -> {
                CoreApi.ClassSummary c = lookup.classes().get(targetId);
                if (c == null) {
                    throw new ResourceNotFoundException("Class", targetId);
                }
                yield c.name();
            }
            case TEACHER -> hr.findEmployee(targetId).map(HrApi.EmployeeSummary::fullName)
                    .orElseThrow(() -> new ResourceNotFoundException("Employee", targetId));
            case ROOM -> {
                CoreApi.ClassroomSummary r = lookup.rooms().get(targetId);
                if (r == null) {
                    throw new ResourceNotFoundException("Classroom", targetId);
                }
                yield r.name();
            }
        };
        DayPlans plans = new DayPlans(periods.findAllOrdered());
        Set<String> planKeys = new TreeSet<>();
        if (view == View.CLASS) {
            UUID levelId = core.findGradeLevel(lookup.classes().get(targetId).gradeLevelId())
                    .map(CoreApi.GradeLevelSummary::levelId).orElse(null);
            plans.planFor(levelId).ifPresent(planKeys::add);
        } else {
            shown.forEach(e -> planKeys.add(DayPlans.key(e.getPeriod().getLevelId())));
            if (planKeys.isEmpty()) {
                plans.planFor(null).ifPresent(planKeys::add);
            }
        }
        Map<UUID, Period> rowPeriods = new LinkedHashMap<>();
        planKeys.stream().flatMap(k -> plans.periods(k).stream())
                .sorted(Comparator.comparing(Period::getStartTime).thenComparing(Period::getSequenceNumber))
                .forEach(p -> rowPeriods.put(p.getId(), p));
        shown.forEach(e -> rowPeriods.putIfAbsent(e.getPeriod().getId(), e.getPeriod()));
        Set<Integer> days = new TreeSet<>(DayPlans.SCHOOL_DAYS);
        shown.forEach(e -> days.add(e.getDayOfWeek()));
        List<TimetableGridResponse.Row> rows = rowPeriods.values().stream()
                .sorted(Comparator.comparing(Period::getStartTime).thenComparing(Period::getSequenceNumber))
                .map(p -> new TimetableGridResponse.Row(p.getId(), p.getName(), p.getStartTime(), p.getEndTime(), p.isBreakPeriod()))
                .toList();
        List<TimetableGridResponse.Cell> cells = shown.stream().map(e -> {
            TimetableNames.Subject subject = lookup.subjects().get(e.getSubjectId());
            return new TimetableGridResponse.Cell(e.getId(), e.getDayOfWeek(), e.getPeriod().getId(), e.getClassId(),
                    lookup.className(e.getClassId()), e.getSubjectId(), subject == null ? null : subject.code(),
                    subject == null ? null : subject.name(), e.getTeacherId(), lookup.teachers().get(e.getTeacherId()),
                    e.getClassroomId(), lookup.roomName(e.getClassroomId()));
        }).toList();
        return new TimetableGridResponse(version.getId(), version.getName(), version.getStatus().name(), view.name(), targetId,
                title, List.copyOf(days), rows, cells);
    }
}
