package com.schoolmanagement.core.domain;

import com.schoolmanagement.core.domain.model.AcademicTerm;
import com.schoolmanagement.core.domain.model.AcademicYear;
import com.schoolmanagement.core.domain.model.CalendarStatus;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AcademicYearTest {

    private static AcademicYear year2027() {
        return AcademicYear.plan("2027", LocalDate.of(2027, 1, 8), LocalDate.of(2027, 12, 5));
    }

    @Test
    void rejectsYearEndingBeforeItStarts() {
        assertThatThrownBy(() -> AcademicYear.plan("2027", LocalDate.of(2027, 5, 1), LocalDate.of(2027, 1, 1)))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void termsMustBeInsideTheYearAndNotOverlap() {
        AcademicYear year = year2027();
        year.addTerm("Term 1", 1, LocalDate.of(2027, 1, 8), LocalDate.of(2027, 6, 6));

        assertThatThrownBy(() -> year.addTerm("Term 2", 2, LocalDate.of(2027, 6, 1), LocalDate.of(2027, 12, 1)))
                .hasMessageContaining("overlap");
        assertThatThrownBy(() -> year.addTerm("Term 2", 2, LocalDate.of(2027, 7, 1), LocalDate.of(2028, 1, 10)))
                .hasMessageContaining("inside");
        assertThatThrownBy(() -> year.addTerm("Again", 1, LocalDate.of(2027, 7, 1), LocalDate.of(2027, 8, 1)))
                .hasMessageContaining("already exists");

        year.addTerm("Term 2", 2, LocalDate.of(2027, 7, 7), LocalDate.of(2027, 12, 5));
        assertThat(year.getTerms()).hasSize(2);
    }

    @Test
    void cannotShrinkYearBelowItsTerms() {
        AcademicYear year = year2027();
        year.addTerm("Term 2", 2, LocalDate.of(2027, 7, 7), LocalDate.of(2027, 12, 5));
        assertThatThrownBy(() -> year.reschedule("2027", LocalDate.of(2027, 1, 8), LocalDate.of(2027, 11, 30)))
                .hasMessageContaining("terms");
    }

    @Test
    void onlyOneActiveTermAtATimeAndYearMustBeActive() {
        AcademicYear year = year2027();
        AcademicTerm first = year.addTerm("Term 1", 1, LocalDate.of(2027, 1, 8), LocalDate.of(2027, 6, 6));
        AcademicTerm second = year.addTerm("Term 2", 2, LocalDate.of(2027, 7, 7), LocalDate.of(2027, 12, 5));

        assertThatThrownBy(() -> year.activateTerm(first)).hasMessageContaining("Activate the academic year");

        year.activate();
        year.activateTerm(first);
        year.activateTerm(second);

        assertThat(first.getStatus()).isEqualTo(CalendarStatus.CLOSED);
        assertThat(second.getStatus()).isEqualTo(CalendarStatus.ACTIVE);
        assertThatThrownBy(() -> year.activateTerm(first)).hasMessageContaining("closed term");
    }

    @Test
    void closingTheYearClosesTermsAndFreezesIt() {
        AcademicYear year = year2027();
        AcademicTerm term = year.addTerm("Term 1", 1, LocalDate.of(2027, 1, 8), LocalDate.of(2027, 6, 6));
        year.activate();
        year.activateTerm(term);

        year.close();

        assertThat(year.getStatus()).isEqualTo(CalendarStatus.CLOSED);
        assertThat(year.isCurrent()).isFalse();
        assertThat(term.getStatus()).isEqualTo(CalendarStatus.CLOSED);
        assertThatThrownBy(() -> year.addTerm("Late", 2, LocalDate.of(2027, 7, 1), LocalDate.of(2027, 8, 1)))
                .hasMessageContaining("closed academic year");
    }
}
