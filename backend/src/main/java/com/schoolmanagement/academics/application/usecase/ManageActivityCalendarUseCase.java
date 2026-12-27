package com.schoolmanagement.academics.application.usecase;

import com.schoolmanagement.academics.application.dto.request.CalendarItemRequest;
import com.schoolmanagement.academics.application.dto.request.CalendarRequest;
import com.schoolmanagement.academics.application.dto.response.CalendarResponse;
import com.schoolmanagement.academics.application.mapper.AcademicsMapper;
import com.schoolmanagement.academics.domain.model.AcademicCalendar;
import com.schoolmanagement.academics.domain.model.AcademicCalendarItem;
import com.schoolmanagement.academics.domain.repository.AcademicCalendarRepository;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** The academic calendar of a year: openings, mid-term breaks, examinations, closings and holidays. */
@Service
public class ManageActivityCalendarUseCase {

    private final AcademicCalendarRepository calendars;
    private final AcademicContext context;
    private final AcademicsMapper mapper;

    public ManageActivityCalendarUseCase(AcademicCalendarRepository calendars, AcademicContext context, AcademicsMapper mapper) {
        this.calendars = calendars;
        this.context = context;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<CalendarResponse> list(UUID academicYearId) {
        return calendars.search(academicYearId).stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public CalendarResponse create(CalendarRequest request) {
        context.requireYear(request.academicYearId());
        return mapper.toResponse(calendars.save(new AcademicCalendar(request.academicYearId(), request.name())));
    }

    @Transactional
    public CalendarResponse rename(UUID id, CalendarRequest request) {
        AcademicCalendar calendar = require(id);
        calendar.rename(request.name());
        return mapper.toResponse(calendar);
    }

    @Transactional
    public CalendarResponse publish(UUID id, boolean published) {
        AcademicCalendar calendar = require(id);
        if (published) {
            if (calendar.getItems().isEmpty()) {
                throw new BusinessRuleViolationException("CALENDAR_EMPTY", "Add at least one activity before publishing.");
            }
            calendar.publish();
        } else {
            calendar.unpublish();
        }
        return mapper.toResponse(calendar);
    }

    @Transactional
    public CalendarResponse addItem(UUID id, CalendarItemRequest request) {
        AcademicCalendar calendar = require(id);
        CoreApi.AcademicYearSummary year = context.requireYear(calendar.getAcademicYearId());
        checkTerm(request.termId(), year.id());
        calendar.addItem(details(request), year.startDate(), year.endDate());
        calendars.flush();
        return mapper.toResponse(calendar);
    }

    @Transactional
    public CalendarResponse updateItem(UUID id, UUID itemId, CalendarItemRequest request) {
        AcademicCalendar calendar = require(id);
        CoreApi.AcademicYearSummary year = context.requireYear(calendar.getAcademicYearId());
        checkTerm(request.termId(), year.id());
        AcademicCalendarItem item = calendar.getItems().stream().filter(i -> i.getId().equals(itemId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Calendar item", itemId));
        item.update(details(request));
        item.checkInside(year.startDate(), year.endDate());
        return mapper.toResponse(calendar);
    }

    @Transactional
    public CalendarResponse removeItem(UUID id, UUID itemId) {
        AcademicCalendar calendar = require(id);
        calendar.removeItem(itemId);
        return mapper.toResponse(calendar);
    }

    @Transactional
    public void delete(UUID id) {
        calendars.delete(require(id));
    }

    private void checkTerm(UUID termId, UUID yearId) {
        if (termId != null && context.findTerm(termId).filter(t -> t.academicYearId().equals(yearId)).isEmpty()) {
            throw new BusinessRuleViolationException("TERM_OTHER_YEAR", "The term does not belong to this academic year.");
        }
    }

    private static AcademicCalendarItem.Details details(CalendarItemRequest r) {
        return new AcademicCalendarItem.Details(r.termId(), r.title(), r.startDate(), r.endDate(), r.activityType());
    }

    private AcademicCalendar require(UUID id) {
        return calendars.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Calendar", id));
    }
}
