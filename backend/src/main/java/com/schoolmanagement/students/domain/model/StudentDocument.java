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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.UUID;

/** An uploaded document. {@code file_url} holds the storage key, never a public URL. */
@Entity
@Table(schema = "students", name = "student_documents")
@AttributeOverride(name = "id", column = @Column(name = "document_id"))
@AuditedEntity
@Getter
public class StudentDocument extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private Student student;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false)
    private DocumentType documentType;

    @Column(name = "file_url", nullable = false)
    private String storageKey;

    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private OffsetDateTime uploadedAt;

    protected StudentDocument() {
    }

    public StudentDocument(Student student, DocumentType documentType, String storageKey) {
        this.student = student;
        this.documentType = documentType;
        this.storageKey = storageKey;
    }

    @PrePersist
    void prePersistDocument() {
        if (uploadedAt == null) {
            uploadedAt = OffsetDateTime.now();
        }
    }

    /** Original (sanitised) file name: the part of the key after "{uuid}-". */
    public String fileName() {
        String last = storageKey.substring(storageKey.lastIndexOf('/') + 1);
        return last.length() > 37 ? last.substring(37) : last;
    }

    @Override
    public UUID owningSchoolId() {
        return student.getSchoolId();
    }
}
