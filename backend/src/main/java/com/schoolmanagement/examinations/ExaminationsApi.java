package com.schoolmanagement.examinations;

import java.util.Optional;
import java.util.UUID;

/** Public API of the examinations module. Works on the current school. */
public interface ExaminationsApi {

    Optional<ExaminationSummary> findExamination(UUID examinationId);

    /** The student's ACTIVE examination number for the examination, if any. */
    Optional<String> activeExaminationNumber(UUID examinationId, UUID studentId);

    /** Published report cards of an examination (for result SMS). */
    java.util.List<PublishedResult> publishedReportCards(UUID examinationId);

    record PublishedResult(UUID reportCardId, UUID studentId, java.math.BigDecimal average, String grade, String division,
                           Integer classPosition, Integer classSize) {
    }

    /** Examination papers scheduled between the two dates (inclusive). */
    java.util.List<ScheduledPaper> schedulesBetween(java.time.LocalDate from, java.time.LocalDate to);

    record ScheduledPaper(UUID scheduleId, UUID examinationId, String examinationName, UUID academicYearId, UUID termId,
                          UUID classId, UUID subjectId, java.time.LocalDate date, java.time.LocalTime startTime,
                          java.time.LocalTime endTime) {
    }

    /** Every examination number of the student (active and cancelled), newest first (portals). */
    java.util.List<StudentExaminationNumber> examinationNumbersOf(UUID studentId);

    /** @param numberStatus ACTIVE or CANCELLED; examinationStatus PLANNED … CLOSED */
    record StudentExaminationNumber(UUID examinationId, String examinationName, UUID academicYearId, UUID termId,
                                    String examinationStatus, String number, String numberStatus,
                                    java.time.OffsetDateTime issuedAt) {
    }

    /** The student's published report cards, oldest first (performance trends across terms and years). */
    java.util.List<ResultHistory> publishedHistory(UUID studentId);

    record ResultHistory(UUID reportCardId, UUID examinationId, String examinationName, UUID academicYearId, UUID termId,
                         String gradingType, java.math.BigDecimal average, String grade, java.math.BigDecimal totalPoints,
                         String division, Integer classPosition, Integer classSize, java.time.OffsetDateTime publishedAt) {
    }

    record ExaminationSummary(UUID id, UUID academicYearId, UUID termId, String name, String type, String status) {
    }
}
