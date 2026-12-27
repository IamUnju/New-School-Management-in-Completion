package com.schoolmanagement.core.application.usecase;

import com.schoolmanagement.core.application.dto.request.AcademicYearRequest;
import com.schoolmanagement.core.application.dto.request.TermRequest;
import com.schoolmanagement.core.application.dto.response.AcademicYearResponse;
import com.schoolmanagement.core.application.mapper.CoreMapper;
import com.schoolmanagement.core.domain.model.AcademicTerm;
import com.schoolmanagement.core.domain.model.AcademicYear;
import com.schoolmanagement.core.domain.repository.AcademicYearRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Academic years and terms of the current school. */
@Service
public class ManageAcademicCalendarUseCase {

    private final AcademicYearRepository years;
    private final CoreMapper mapper;

    public ManageAcademicCalendarUseCase(AcademicYearRepository years, CoreMapper mapper) {
        this.years = years;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<AcademicYearResponse> list() {
        return years.findAllByOrderByStartDateDesc().stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public AcademicYearResponse create(AcademicYearRequest request) {
        if (years.existsByNameIgnoreCase(request.name().trim())) {
            throw new BusinessRuleViolationException("YEAR_EXISTS", "An academic year with this name already exists.");
        }
        return mapper.toResponse(years.save(AcademicYear.plan(request.name(), request.startDate(), request.endDate())));
    }

    @Transactional
    public AcademicYearResponse update(UUID yearId, AcademicYearRequest request) {
        if (years.existsByNameIgnoreCaseAndIdNot(request.name().trim(), yearId)) {
            throw new BusinessRuleViolationException("YEAR_EXISTS", "An academic year with this name already exists.");
        }
        AcademicYear year = year(yearId);
        year.reschedule(request.name(), request.startDate(), request.endDate());
        return mapper.toResponse(year);
    }

    /** Makes the year current; the previously current year stays ACTIVE but is no longer current. */
    @Transactional
    public AcademicYearResponse activate(UUID yearId) {
        AcademicYear year = year(yearId);
        years.findByCurrentTrue().filter(previous -> !previous.equals(year)).ifPresent(previous -> {
            previous.unmarkCurrent();
            years.flush(); // the partial unique index allows only one current year per school
        });
        year.activate();
        return mapper.toResponse(year);
    }

    @Transactional
    public AcademicYearResponse close(UUID yearId) {
        AcademicYear year = year(yearId);
        year.close();
        return mapper.toResponse(year);
    }

    @Transactional
    public AcademicYearResponse addTerm(UUID yearId, TermRequest request) {
        AcademicYear year = year(yearId);
        year.addTerm(request.name(), request.termNumber(), request.startDate(), request.endDate());
        years.flush();
        return mapper.toResponse(year);
    }

    @Transactional
    public AcademicYearResponse updateTerm(UUID termId, TermRequest request) {
        AcademicYear year = yearOfTerm(termId);
        year.rescheduleTerm(term(year, termId), request.name(), request.termNumber(), request.startDate(), request.endDate());
        return mapper.toResponse(year);
    }

    @Transactional
    public AcademicYearResponse activateTerm(UUID termId) {
        AcademicYear year = yearOfTerm(termId);
        year.activateTerm(term(year, termId));
        return mapper.toResponse(year);
    }

    @Transactional
    public AcademicYearResponse closeTerm(UUID termId) {
        AcademicYear year = yearOfTerm(termId);
        year.closeTerm(term(year, termId));
        return mapper.toResponse(year);
    }

    private AcademicYear year(UUID yearId) {
        return years.findWithTerms(yearId).orElseThrow(() -> new ResourceNotFoundException("Academic year", yearId));
    }

    private AcademicYear yearOfTerm(UUID termId) {
        return years.findByTermId(termId).orElseThrow(() -> new ResourceNotFoundException("Term", termId));
    }

    private static AcademicTerm term(AcademicYear year, UUID termId) {
        return year.getTerms().stream().filter(t -> t.getId().equals(termId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Term", termId));
    }
}
