package com.schoolmanagement.reporting.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Read models of the parent and student portals (composed from the public APIs of the owning modules). */
public final class PortalResponses {

    private PortalResponses() {
    }

    /**
     * A child the signed-in parent may follow (or the signed-in student themself).
     *
     * @param self true when this is the signed-in student's own record
     */
    public record Child(UUID studentId, String admissionNumber, String fullName, String gender, String status,
                        UUID classId, String className, String gradeLevelName, boolean self) {
    }

    /** @param percent present (PRESENT + LATE) out of present + absent days this term; null when nothing was marked */
    public record Attendance(LocalDate from, LocalDate to, int present, int absent, BigDecimal percent) {
    }

    /**
     * @param balance    everything still owed on the child's invoices (all terms)
     * @param percentPaid of this term's billing (100 when nothing is billed)
     */
    public record Fees(String controlNumber, String currencyCode, BigDecimal balance, BigDecimal termBilled,
                       BigDecimal termPaid, BigDecimal arrears, BigDecimal percentPaid) {
    }

    /** @param status ACTIVE or CANCELLED */
    public record ExamNumber(UUID examinationId, String examinationName, String examinationStatus, String number,
                             String status, OffsetDateTime issuedAt) {
    }

    /** One published result, oldest first, for the trend chart. */
    public record ResultPoint(UUID reportCardId, String examinationName, String termName, String academicYearName,
                              BigDecimal average, String grade, String division, BigDecimal totalPoints,
                              Integer classPosition, Integer classSize, OffsetDateTime publishedAt) {
    }

    public record ChildOverview(Child child, String academicYearName, String termName, Attendance attendance, Fees fees,
                                List<ExamNumber> examNumbers, List<ResultPoint> results, List<CalendarItem> upcoming,
                                int activeAnnouncements) {
    }

    /** @param kind EVENT, HOLIDAY or EXAM (a paper of the child's class) */
    public record CalendarItem(String kind, UUID id, String title, String type, LocalDate startDate, LocalDate endDate,
                               OffsetDateTime start, OffsetDateTime end, boolean allDay, String location) {
    }

    public record Announcement(UUID id, String title, String content, OffsetDateTime publishedAt, OffsetDateTime expiresAt) {
    }
}
