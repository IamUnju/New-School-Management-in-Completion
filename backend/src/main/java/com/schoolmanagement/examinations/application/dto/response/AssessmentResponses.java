package com.schoolmanagement.examinations.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Responses for assessments, mark sheets, assignments and examination subjects / schedules. */
public final class AssessmentResponses {

    private AssessmentResponses() {
    }

    /** A class subject the signed-in user may work on (their own, or all for examination managers). */
    public record TeachingSubject(UUID classSubjectId, UUID classId, String className, UUID subjectId, String subjectCode,
                                  String subjectName, String teacherName, boolean mine) {
    }

    public record AssessmentResponse(UUID id, UUID classSubjectId, UUID classId, String className, UUID subjectId,
                                     String subjectName, UUID termId, UUID assessmentTypeId, String typeCode,
                                     String typeName, UUID examinationId, String title, String instructions,
                                     String attachmentName, LocalDate assessmentDate, LocalDate dueDate,
                                     BigDecimal maximumMarks, BigDecimal weightPercentage, String status,
                                     boolean acceptsSubmissions, boolean marksSubmitted, OffsetDateTime marksSubmittedAt,
                                     int marksEntered, int submissions, OffsetDateTime createdAt) {
    }

    /**
     * @param eligible false on a main-examination paper when the student has no ACTIVE examination number
     */
    public record MarkRow(UUID studentId, String admissionNumber, String studentName, String examinationNumber,
                          boolean eligible, String status, BigDecimal marks, String competencyGrade, String comment,
                          String submissionName, OffsetDateTime turnedInAt) {
    }

    /**
     * @param editable  the signed-in user may change marks now
     * @param lockReason why marks cannot be changed (null when editable)
     */
    public record MarkSheetResponse(AssessmentResponse assessment, String gradingType, List<String> competencyGrades,
                                    boolean editable, String lockReason, List<MarkRow> rows) {
    }

    /** An assignment as the student sees it. */
    public record StudentAssignment(UUID assessmentId, String subjectName, String typeName, String title,
                                    String instructions, String attachmentName, LocalDate assessmentDate,
                                    LocalDate dueDate, BigDecimal maximumMarks, boolean open, String submissionName,
                                    OffsetDateTime turnedInAt, BigDecimal marks, String competencyGrade,
                                    String markStatus, String teacherComment) {
    }

    public record ExaminationSubjectResponse(UUID id, UUID subjectId, String subjectCode, String subjectName,
                                             BigDecimal maximumMarks, BigDecimal passMarks, int papers) {
    }

    public record ScheduleResponse(UUID id, UUID examinationSubjectId, UUID subjectId, String subjectName, UUID classId,
                                   String className, LocalDate date, LocalTime startTime, LocalTime endTime,
                                   UUID classroomId, String classroomName) {
    }

    public record PapersResponse(int created, int existing, int classesWithoutSubject) {
    }
}
