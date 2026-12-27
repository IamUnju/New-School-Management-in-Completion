package com.schoolmanagement.examinations.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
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

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/** A subject sat in an examination, with its maximum and pass marks. Papers are created per class from it. */
@Entity
@Table(schema = "examinations", name = "examination_subjects")
@AttributeOverride(name = "id", column = @Column(name = "examination_subject_id"))
@AuditedEntity
@Getter
public class ExaminationSubject extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "examination_id", nullable = false, updatable = false)
    private Examination examination;

    @Column(name = "subject_id", nullable = false, updatable = false)
    private UUID subjectId;

    @Column(name = "maximum_marks", nullable = false)
    private BigDecimal maximumMarks;

    @Column(name = "pass_marks")
    private BigDecimal passMarks;

    protected ExaminationSubject() {
    }

    public ExaminationSubject(Examination examination, UUID subjectId, BigDecimal maximumMarks, BigDecimal passMarks) {
        this.examination = Objects.requireNonNull(examination);
        this.subjectId = Objects.requireNonNull(subjectId);
        change(maximumMarks, passMarks);
    }

    public void change(BigDecimal maximum, BigDecimal pass) {
        if (maximum == null || maximum.signum() <= 0) {
            throw new BusinessRuleViolationException("INVALID_MAXIMUM", "Maximum marks must be more than 0.");
        }
        if (pass != null && (pass.signum() < 0 || pass.compareTo(maximum) > 0)) {
            throw new BusinessRuleViolationException("INVALID_PASS_MARK", "The pass mark must be between 0 and the maximum.");
        }
        this.maximumMarks = maximum;
        this.passMarks = pass;
    }

    @Override
    public UUID owningSchoolId() {
        return examination.getSchoolId();
    }
}
