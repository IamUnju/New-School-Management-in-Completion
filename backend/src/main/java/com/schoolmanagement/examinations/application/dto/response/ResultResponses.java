package com.schoolmanagement.examinations.application.dto.response;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Responses of result computation, review, approval and report cards. */
public final class ResultResponses {

    private ResultResponses() {
    }

    public record ComputationResponse(int students, int subjectResults, int reportCards, int classes,
                                      List<String> warnings) {
    }

    /** {@code status}: NONE, DRAFT, APPROVED, REJECTED or PUBLISHED (MIXED when the class is partly recomputed). */
    public record ClassResults(UUID classId, String className, String gradeLevelName, int students, String status,
                               BigDecimal average, String rejectionReason, OffsetDateTime approvedAt,
                               int papersSubmitted, int papers) {
    }

    public record ResultsOverview(UUID examinationId, String examinationName, String examinationStatus,
                                  boolean canCompute, boolean canPublish, List<ClassResults> classes,
                                  boolean publicationPending, String publicationWaitingFor) {
    }

    public record SubjectColumn(UUID subjectId, String code, String name) {
    }

    public record Cell(BigDecimal percentage, String grade, BigDecimal points, Integer position) {
    }

    public record BroadsheetRow(UUID studentId, UUID reportCardId, String admissionNumber, String studentName,
                                Map<UUID, Cell> cells, BigDecimal average, String grade, BigDecimal totalPoints,
                                String division, Integer position, Integer gradeLevelPosition, String status) {
    }

    /** One class's results: rows by position, plus how many students got each grade / division. */
    public record Broadsheet(UUID examinationId, String examinationName, UUID classId, String className,
                             String gradingType, String status, List<SubjectColumn> subjects, List<BroadsheetRow> rows,
                             Map<String, Long> gradeCounts, Map<String, Long> divisionCounts, BigDecimal classAverage) {
    }

    public record SubjectLine(UUID subjectId, String subjectCode, String subjectName, BigDecimal percentage, String grade,
                              BigDecimal points, String remarks, Integer position, String teacherComment) {
    }

    public record Comment(String type, UUID subjectId, String text) {
    }

    public record ReportCardResponse(UUID id, UUID studentId, String admissionNumber, String studentName,
                                     UUID examinationId, String examinationName, String termName, String className,
                                     String gradeLevelName, String gradingType, String status, BigDecimal average,
                                     String grade, BigDecimal totalPoints, String division, int subjects,
                                     Integer classPosition, Integer classSize, Integer gradeLevelPosition,
                                     Integer gradeLevelSize, int daysPresent, int daysAbsent, OffsetDateTime publishedAt,
                                     List<SubjectLine> subjectLines, List<Comment> comments,
                                     List<GradingResponses.Grade> gradingKey) {
    }
}
