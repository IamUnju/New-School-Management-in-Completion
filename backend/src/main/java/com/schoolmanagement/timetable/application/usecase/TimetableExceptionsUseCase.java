package com.schoolmanagement.timetable.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.timetable.application.dto.request.ExceptionRequest;
import com.schoolmanagement.timetable.application.dto.response.ExceptionResponse;
import com.schoolmanagement.timetable.domain.model.TimetableEntry;
import com.schoolmanagement.timetable.domain.model.TimetableException;
import com.schoolmanagement.timetable.domain.model.VersionStatus;
import com.schoolmanagement.timetable.domain.repository.TimetableEntryRepository;
import com.schoolmanagement.timetable.domain.repository.TimetableExceptionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Day-to-day changes to the published timetable: a teacher is absent for a lesson on a date and a replacement
 * teacher (who must be free at that time) covers it.
 */
@Service
public class TimetableExceptionsUseCase {

    private final TimetableEntryRepository entries;
    private final TimetableExceptionRepository exceptions;
    private final TimetableNames names;
    private final CoreApi core;
    private final HrApi hr;

    public TimetableExceptionsUseCase(TimetableEntryRepository entries, TimetableExceptionRepository exceptions,
                                      TimetableNames names, CoreApi core, HrApi hr) {
        this.entries = entries;
        this.exceptions = exceptions;
        this.names = names;
        this.core = core;
        this.hr = hr;
    }

    @Transactional(readOnly = true)
    public List<ExceptionResponse> onDate(LocalDate date) {
        return respond(exceptions.findOnDate(TenantContext.requireSchoolId(), date));
    }

    @Transactional
    public ExceptionResponse create(UUID entryId, ExceptionRequest request) {
        UUID schoolId = TenantContext.requireSchoolId();
        TimetableEntry entry = entries.findOne(schoolId, entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Timetable entry", entryId));
        if (entry.getVersion().getStatus() != VersionStatus.PUBLISHED) {
            throw new BusinessRuleViolationException("VERSION_NOT_PUBLISHED", "Changes for a date apply to the published timetable only.");
        }
        LocalDate date = request.date();
        if (date.getDayOfWeek().getValue() != entry.getDayOfWeek()) {
            throw new BusinessRuleViolationException("WRONG_WEEKDAY", "This lesson does not take place on that day of the week.");
        }
        CoreApi.AcademicYearSummary year = core.findAcademicYear(entry.getVersion().getAcademicYearId()).orElseThrow();
        if (date.isBefore(year.startDate()) || date.isAfter(year.endDate())) {
            throw new BusinessRuleViolationException("DATE_OUTSIDE_YEAR", "The date is outside the academic year.");
        }
        if (exceptions.exists(entryId, date)) {
            throw new BusinessRuleViolationException("EXCEPTION_EXISTS", "This lesson already has a change on that date.");
        }
        UUID replacement = request.replacementTeacherId();
        if (replacement != null) {
            if (replacement.equals(entry.getTeacherId())) {
                throw new BusinessRuleViolationException("SAME_TEACHER", "Choose a different teacher to cover the lesson.");
            }
            HrApi.EmployeeSummary teacher = hr.findEmployee(replacement)
                    .orElseThrow(() -> new ResourceNotFoundException("Employee", replacement));
            if (!teacher.teacher() || !teacher.active()) {
                throw new BusinessRuleViolationException("NOT_A_TEACHER", teacher.fullName() + " is not an active teacher.");
            }
            if (busy(schoolId, entry, replacement, date)) {
                throw new BusinessRuleViolationException("REPLACEMENT_BUSY", teacher.fullName() + " is teaching at that time.");
            }
        }
        TimetableException created = exceptions.save(new TimetableException(entry, date, request.reason(), replacement));
        return respond(List.of(created)).getFirst();
    }

    @Transactional
    public void delete(UUID id) {
        exceptions.delete(exceptions.findOne(TenantContext.requireSchoolId(), id)
                .orElseThrow(() -> new ResourceNotFoundException("Timetable change", id)));
    }

    /** Teaching their own lesson at that time (unless it is itself cancelled that day) or covering another one. */
    private boolean busy(UUID schoolId, TimetableEntry entry, UUID teacherId, LocalDate date) {
        List<TimetableException> sameDay = exceptions.findOnDate(schoolId, date);
        Set<UUID> cancelledForThem = sameDay.stream().map(x -> x.getEntry().getId()).collect(Collectors.toSet());
        boolean ownLesson = entries.findForVersion(schoolId, entry.getVersion().getId()).stream()
                .anyMatch(e -> e.getTeacherId().equals(teacherId) && e.getDayOfWeek() == entry.getDayOfWeek()
                        && e.getPeriod().overlaps(entry.getPeriod()) && !cancelledForThem.contains(e.getId()));
        boolean covering = sameDay.stream().anyMatch(x -> teacherId.equals(x.getReplacementTeacherId())
                && x.getEntry().getPeriod().overlaps(entry.getPeriod()));
        return ownLesson || covering;
    }

    private List<ExceptionResponse> respond(List<TimetableException> found) {
        if (found.isEmpty()) {
            return List.of();
        }
        Set<UUID> teacherIds = new HashSet<>();
        found.forEach(x -> {
            teacherIds.add(x.getEntry().getTeacherId());
            if (x.getReplacementTeacherId() != null) {
                teacherIds.add(x.getReplacementTeacherId());
            }
        });
        TimetableNames.Lookup lookup = names.forYear(found.getFirst().getEntry().getVersion().getAcademicYearId(), teacherIds);
        return found.stream().map(x -> {
            TimetableEntry e = x.getEntry();
            TimetableNames.Subject subject = lookup.subjects().get(e.getSubjectId());
            return new ExceptionResponse(x.getId(), e.getId(), x.getDate(), x.getReason(), e.getTeacherId(),
                    lookup.teachers().get(e.getTeacherId()), x.getReplacementTeacherId(),
                    x.getReplacementTeacherId() == null ? null : lookup.teachers().get(x.getReplacementTeacherId()),
                    lookup.className(e.getClassId()), subject == null ? null : subject.name(), e.getPeriod().getName(),
                    e.getPeriod().getStartTime(), e.getPeriod().getEndTime());
        }).toList();
    }
}
