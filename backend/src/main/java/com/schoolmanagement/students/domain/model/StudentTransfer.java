package com.schoolmanagement.students.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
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
import java.util.UUID;

/** A move between classes, or out of the school (toClassId null). */
@Entity
@Table(schema = "students", name = "student_transfers")
@AttributeOverride(name = "id", column = @Column(name = "transfer_id"))
@AuditedEntity
@Getter
public class StudentTransfer extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private Student student;

    @Column(name = "from_class_id", updatable = false)
    private UUID fromClassId;

    @Column(name = "to_class_id", updatable = false)
    private UUID toClassId;

    @Column(name = "transfer_date", nullable = false, updatable = false)
    private LocalDate transferDate;

    @Column(name = "reason", updatable = false)
    private String reason;

    protected StudentTransfer() {
    }

    public StudentTransfer(Student student, UUID fromClassId, UUID toClassId, LocalDate transferDate, String reason) {
        this.student = student;
        this.fromClassId = fromClassId;
        this.toClassId = toClassId;
        this.transferDate = transferDate;
        this.reason = Student.blankToNull(reason);
    }

    public boolean leftSchool() {
        return toClassId == null;
    }

    @Override
    public UUID owningSchoolId() {
        return student.getSchoolId();
    }
}
