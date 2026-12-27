package com.schoolmanagement.academics.domain.model;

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

@Entity
@Table(schema = "academics", name = "combination_subjects")
@AttributeOverride(name = "id", column = @Column(name = "combination_subject_id"))
@AuditedEntity
@Getter
public class CombinationSubject extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "combination_id", nullable = false, updatable = false)
    private SubjectCombination combination;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false, updatable = false)
    private Subject subject;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false)
    private CombinationSubjectType type;

    protected CombinationSubject() {
    }

    CombinationSubject(SubjectCombination combination, Subject subject, CombinationSubjectType type) {
        this.combination = combination;
        this.subject = subject;
        this.type = type;
    }

    void changeType(CombinationSubjectType newType) {
        this.type = newType;
    }

    @Override
    public UUID owningSchoolId() {
        return combination.getSchoolId();
    }
}
