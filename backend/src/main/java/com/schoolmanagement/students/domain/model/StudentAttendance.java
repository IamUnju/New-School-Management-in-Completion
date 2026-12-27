package com.schoolmanagement.students.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.SchoolScoped;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDate;
import java.util.UUID;

/** Daily attendance: one row per student per day. */
@Entity
@Table(schema = "students", name = "student_attendance")
@AttributeOverride(name = "id", column = @Column(name = "attendance_id"))
@Getter
public class StudentAttendance extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private Student student;

    @Column(name = "class_id", nullable = false)
    private UUID classId;

    @Column(name = "attendance_date", nullable = false, updatable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private AttendanceStatus status;

    @Column(name = "remarks")
    private String remarks;

    protected StudentAttendance() {
    }

    public StudentAttendance(Student student, UUID classId, LocalDate date, AttendanceStatus status, String remarks) {
        this.student = student;
        this.classId = classId;
        this.date = date;
        this.status = status;
        this.remarks = Student.blankToNull(remarks);
    }

    /** Returns true when the student newly became ABSENT (a StudentAbsentEvent is due). */
    public boolean mark(UUID newClassId, AttendanceStatus newStatus, String newRemarks) {
        boolean becameAbsent = newStatus == AttendanceStatus.ABSENT && status != AttendanceStatus.ABSENT;
        this.classId = newClassId;
        this.status = newStatus;
        this.remarks = Student.blankToNull(newRemarks);
        return becameAbsent;
    }

    @Override
    public UUID owningSchoolId() {
        return student.getSchoolId();
    }
}
