package com.schoolmanagement.hr.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;

/** A stored file of an employee (contract scan, certificate, ID). The key points into file storage. */
@Entity
@Table(schema = "hr", name = "employee_documents")
@AttributeOverride(name = "id", column = @Column(name = "document_id"))
@Getter
public class EmployeeDocument extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, updatable = false)
    private Employee employee;

    @Column(name = "document_type", nullable = false)
    private String type;

    @Column(name = "file_url", nullable = false)
    private String storageKey;

    @Column(name = "file_name")
    private String fileName;

    @Column(name = "uploaded_at", nullable = false)
    private OffsetDateTime uploadedAt;

    protected EmployeeDocument() {
    }

    public EmployeeDocument(Employee employee, String type, String storageKey, String fileName, OffsetDateTime now) {
        this.employee = employee;
        this.type = type;
        this.storageKey = storageKey;
        this.fileName = fileName;
        this.uploadedAt = now;
    }
}
