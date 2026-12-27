package com.schoolmanagement.examinations.domain;

import com.schoolmanagement.examinations.domain.service.ExaminationNumberFormat;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ExaminationNumberFormatTest {

    @Test
    void followsTheSchoolYearTermGradeSequencePattern() {
        assertThat(ExaminationNumberFormat.format("nss", "2027", LocalDate.of(2027, 1, 8), 1, "F2", 45))
                .isEqualTo("NSS-2027-T1-F2-0045");
    }

    @Test
    void splitYearNamesUseTheLastYearAndOtherNamesUseTheStartDate() {
        assertThat(ExaminationNumberFormat.format("NSS", "2026/2027", LocalDate.of(2026, 9, 1), 2, "STD7", 1))
                .isEqualTo("NSS-2027-T2-STD7-0001");
        assertThat(ExaminationNumberFormat.format("NSS", "Mwaka wa masomo", LocalDate.of(2028, 1, 5), 1, "F 1", 12))
                .isEqualTo("NSS-2028-T1-F1-0012");
    }
}
