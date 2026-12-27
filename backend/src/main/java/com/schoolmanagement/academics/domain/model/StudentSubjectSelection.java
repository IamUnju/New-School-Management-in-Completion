package com.schoolmanagement.academics.domain.model;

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

import java.util.UUID;

/** An optional (elective) class subject chosen by one student's enrollment, e.g. O-Level Commerce. */
@Entity
@Table(schema = "academics", name = "student_subject_selections")
@AttributeOverride(name = "id", column = @Column(name = "selection_id"))
@AuditedEntity
@Getter
public class StudentSubjectSelection extends BaseEntity implements SchoolScoped {

    @Column(name = "enrollment_id", nullable = false, updatable = false)
    private UUID enrollmentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_subject_id", nullable = false, updatable = false)
    private ClassSubject classSubject;

    protected StudentSubjectSelection() {
    }

    public StudentSubjectSelection(UUID enrollmentId, ClassSubject classSubject) {
        this.enrollmentId = enrollmentId;
        this.classSubject = classSubject;
    }

    @Override
    public UUID owningSchoolId() {
        return classSubject.getSubject().getSchoolId();
    }
}
