package com.schoolmanagement.examinations.application.dto.request;

import com.schoolmanagement.examinations.domain.model.MarkStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Requests for assessments, marks and examination subjects / schedules. */
public final class AssessmentRequests {

    private AssessmentRequests() {
    }

    public record AssessmentRequest(@NotNull UUID classSubjectId, @NotNull UUID termId, @NotNull UUID assessmentTypeId,
                                    @NotBlank @Size(max = 200) String title, @Size(max = 5000) String instructions,
                                    LocalDate assessmentDate, LocalDate dueDate,
                                    @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("9999") BigDecimal maximumMarks,
                                    @DecimalMin("0") @DecimalMax("100") BigDecimal weightPercentage,
                                    boolean acceptsSubmissions) {
    }

    /**
     * One row of the mark sheet.
     *
     * @param status DRAFT (marks / competency grade, may be empty), ABSENT or EXEMPT
     */
    public record MarkEntry(@NotNull UUID studentId, @NotNull MarkStatus status,
                            @DecimalMin("0") @DecimalMax("9999") BigDecimal marks,
                            @Size(max = 50) String competencyGrade, @Size(max = 500) String comment) {
    }

    public record MarksRequest(@NotNull @Size(min = 1, max = 500) List<@Valid MarkEntry> marks) {
    }

    public record ExaminationSubjectEntry(@NotNull UUID subjectId,
                                          @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("9999") BigDecimal maximumMarks,
                                          @DecimalMin("0") @DecimalMax("9999") BigDecimal passMarks) {
    }

    public record ExaminationSubjectsRequest(@NotNull @Size(max = 40) List<@Valid ExaminationSubjectEntry> subjects) {
    }

    public record ScheduleRequest(@NotNull UUID examinationSubjectId, @NotNull UUID classId, @NotNull LocalDate date,
                                  @NotNull LocalTime startTime, @NotNull LocalTime endTime, UUID classroomId) {
    }
}
