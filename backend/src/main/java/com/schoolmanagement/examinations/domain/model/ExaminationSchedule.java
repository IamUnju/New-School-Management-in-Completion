package com.schoolmanagement.examinations.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.SchoolScoped;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;
import java.util.UUID;

/** When and where a class sits an examination subject. */
@Entity
@Table(schema = "examinations", name = "examination_schedules")
@AttributeOverride(name = "id", column = @Column(name = "schedule_id"))
@Getter
public class ExaminationSchedule extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "examination_subject_id", nullable = false, updatable = false)
    private ExaminationSubject examinationSubject;

    @Column(name = "class_id", nullable = false, updatable = false)
    private UUID classId;

    @Column(name = "examination_date", nullable = false)
    private LocalDate date;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "classroom_id")
    private UUID classroomId;

    protected ExaminationSchedule() {
    }

    public ExaminationSchedule(ExaminationSubject subject, UUID classId, LocalDate date, LocalTime start, LocalTime end,
                               UUID classroomId) {
        this.examinationSubject = Objects.requireNonNull(subject);
        this.classId = Objects.requireNonNull(classId);
        change(date, start, end, classroomId);
    }

    public void change(LocalDate newDate, LocalTime start, LocalTime end, UUID room) {
        if (newDate == null || start == null || end == null || !end.isAfter(start)) {
            throw new BusinessRuleViolationException("INVALID_TIME", "Give a date and an end time after the start time.");
        }
        Examination exam = examinationSubject.getExamination();
        if ((exam.getStartDate() != null && newDate.isBefore(exam.getStartDate()))
                || (exam.getEndDate() != null && newDate.isAfter(exam.getEndDate()))) {
            throw new BusinessRuleViolationException("OUTSIDE_EXAMINATION",
                    "The date must fall within the examination dates.");
        }
        this.date = newDate;
        this.startTime = start;
        this.endTime = end;
        this.classroomId = room;
    }

    /** Two sittings overlap in time on the same day. */
    public boolean overlaps(LocalDate otherDate, LocalTime otherStart, LocalTime otherEnd) {
        return date.equals(otherDate) && startTime.isBefore(otherEnd) && otherStart.isBefore(endTime);
    }

    @Override
    public UUID owningSchoolId() {
        return examinationSubject.owningSchoolId();
    }
}
