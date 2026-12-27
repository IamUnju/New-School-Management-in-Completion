package com.schoolmanagement.core.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * An academic year with its terms. Rules: end after start; terms lie inside the year, do not overlap
 * and have unique numbers; at most one term is ACTIVE; a CLOSED year cannot change.
 */
@Entity
@Table(schema = "core", name = "academic_years")
@AttributeOverride(name = "id", column = @Column(name = "academic_year_id"))
@AuditedEntity
@Getter
public class AcademicYear extends TenantOwnedEntity {

    @Column(name = "year_name", nullable = false)
    private String name;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "is_current", nullable = false)
    private boolean current;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private CalendarStatus status;

    @OneToMany(mappedBy = "academicYear", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("termNumber")
    private List<AcademicTerm> terms = new ArrayList<>();

    protected AcademicYear() {
    }

    public static AcademicYear plan(String name, LocalDate startDate, LocalDate endDate) {
        AcademicYear year = new AcademicYear();
        year.status = CalendarStatus.PLANNED;
        year.reschedule(name, startDate, endDate);
        return year;
    }

    public void reschedule(String newName, LocalDate newStart, LocalDate newEnd) {
        ensureNotClosed();
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("Year name is required");
        }
        if (newStart == null || newEnd == null || !newEnd.isAfter(newStart)) {
            throw new BusinessRuleViolationException("YEAR_DATES", "The year must end after it starts.");
        }
        for (AcademicTerm term : terms) {
            if (term.getStartDate().isBefore(newStart) || term.getEndDate().isAfter(newEnd)) {
                throw new BusinessRuleViolationException("YEAR_DATES", "All terms must stay inside the year dates.");
            }
        }
        this.name = newName.trim();
        this.startDate = newStart;
        this.endDate = newEnd;
    }

    public AcademicTerm addTerm(String termName, int termNumber, LocalDate termStart, LocalDate termEnd) {
        ensureNotClosed();
        validateTerm(null, termNumber, termStart, termEnd);
        AcademicTerm term = new AcademicTerm(this, termName, termNumber, termStart, termEnd);
        terms.add(term);
        return term;
    }

    public void rescheduleTerm(AcademicTerm term, String termName, int termNumber, LocalDate termStart, LocalDate termEnd) {
        ensureNotClosed();
        ensureOwnTerm(term);
        validateTerm(term, termNumber, termStart, termEnd);
        term.reschedule(termName, termNumber, termStart, termEnd);
    }

    /** Makes this the school's current year. The caller clears the previous current year first. */
    public void activate() {
        ensureNotClosed();
        status = CalendarStatus.ACTIVE;
        current = true;
    }

    public void unmarkCurrent() {
        current = false;
    }

    /** Closes the year and all its terms. */
    public void close() {
        if (status != CalendarStatus.ACTIVE) {
            throw new BusinessRuleViolationException("YEAR_NOT_ACTIVE", "Only an active year can be closed.");
        }
        terms.forEach(AcademicTerm::close);
        status = CalendarStatus.CLOSED;
        current = false;
    }

    /** Activates the term; a previously active term of this year is closed. The year must be active. */
    public void activateTerm(AcademicTerm term) {
        ensureOwnTerm(term);
        if (status != CalendarStatus.ACTIVE) {
            throw new BusinessRuleViolationException("YEAR_NOT_ACTIVE", "Activate the academic year before its terms.");
        }
        if (term.getStatus() == CalendarStatus.CLOSED) {
            throw new BusinessRuleViolationException("TERM_CLOSED", "A closed term cannot be reopened.");
        }
        terms.stream().filter(other -> other != term && other.getStatus() == CalendarStatus.ACTIVE)
                .forEach(AcademicTerm::close);
        term.activate();
    }

    public void closeTerm(AcademicTerm term) {
        ensureOwnTerm(term);
        if (term.getStatus() != CalendarStatus.ACTIVE) {
            throw new BusinessRuleViolationException("TERM_NOT_ACTIVE", "Only an active term can be closed.");
        }
        term.close();
    }

    public List<AcademicTerm> getTerms() {
        return Collections.unmodifiableList(terms);
    }

    private void validateTerm(AcademicTerm self, int termNumber, LocalDate termStart, LocalDate termEnd) {
        if (termNumber < 1 || termNumber > 6) {
            throw new BusinessRuleViolationException("TERM_NUMBER", "Term number must be between 1 and 6.");
        }
        if (termStart == null || termEnd == null || !termEnd.isAfter(termStart)) {
            throw new BusinessRuleViolationException("TERM_DATES", "The term must end after it starts.");
        }
        if (termStart.isBefore(startDate) || termEnd.isAfter(endDate)) {
            throw new BusinessRuleViolationException("TERM_OUTSIDE_YEAR", "The term must lie inside the academic year.");
        }
        for (AcademicTerm other : terms) {
            if (other == self) {
                continue;
            }
            if (other.getTermNumber() == termNumber) {
                throw new BusinessRuleViolationException("TERM_NUMBER_TAKEN", "Term " + termNumber + " already exists.");
            }
            boolean overlaps = !termEnd.isBefore(other.getStartDate()) && !termStart.isAfter(other.getEndDate());
            if (overlaps) {
                throw new BusinessRuleViolationException("TERM_OVERLAP", "Terms must not overlap (" + other.getName() + ").");
            }
        }
    }

    private void ensureNotClosed() {
        if (status == CalendarStatus.CLOSED) {
            throw new BusinessRuleViolationException("YEAR_CLOSED", "A closed academic year cannot be changed.");
        }
    }

    private void ensureOwnTerm(AcademicTerm term) {
        if (!terms.contains(term)) {
            throw new IllegalArgumentException("Term does not belong to this year");
        }
    }
}
