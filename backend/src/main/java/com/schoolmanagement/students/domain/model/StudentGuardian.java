package com.schoolmanagement.students.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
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

import java.util.UUID;

/** Link between a student and a guardian; exactly one link per student is the primary contact. */
@Entity
@Table(schema = "students", name = "student_guardians")
@AttributeOverride(name = "id", column = @Column(name = "student_guardian_id"))
@AuditedEntity
@Getter
public class StudentGuardian extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "guardian_id", nullable = false, updatable = false)
    private Guardian guardian;

    @Enumerated(EnumType.STRING)
    @Column(name = "relationship", nullable = false)
    private Relationship relationship;

    @Column(name = "is_primary_contact", nullable = false)
    private boolean primaryContact;

    @Column(name = "is_fee_responsible", nullable = false)
    private boolean feeResponsible;

    protected StudentGuardian() {
    }

    StudentGuardian(Student student, Guardian guardian, Relationship relationship, boolean primaryContact,
                    boolean feeResponsible) {
        this.student = student;
        this.guardian = guardian;
        this.relationship = relationship == null ? Relationship.GUARDIAN : relationship;
        this.primaryContact = primaryContact;
        this.feeResponsible = feeResponsible;
    }

    public void update(Relationship newRelationship, boolean newFeeResponsible) {
        if (newRelationship != null) {
            this.relationship = newRelationship;
        }
        this.feeResponsible = newFeeResponsible;
    }

    public void makePrimary() {
        this.primaryContact = true;
    }

    void clearPrimary() {
        this.primaryContact = false;
    }

    @Override
    public UUID owningSchoolId() {
        return student.getSchoolId();
    }
}
