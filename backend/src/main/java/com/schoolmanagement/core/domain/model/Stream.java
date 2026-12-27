package com.schoolmanagement.core.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.Locale;

/** A parallel division of a grade (A, B, Blue ...). */
@Entity
@Table(schema = "core", name = "streams")
@AttributeOverride(name = "id", column = @Column(name = "stream_id"))
@AuditedEntity
@Getter
public class Stream extends TenantOwnedEntity {

    @Column(name = "stream_name", nullable = false)
    private String name;

    @Column(name = "stream_code", nullable = false)
    private String code;

    protected Stream() {
    }

    public Stream(String name, String code) {
        update(name, code);
    }

    public void update(String newName, String newCode) {
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("Stream name is required");
        }
        String candidateCode = newCode == null || newCode.isBlank() ? newName : newCode;
        this.name = newName.trim();
        this.code = candidateCode.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_]", "");
        if (this.code.isEmpty() || this.code.length() > 20) {
            throw new IllegalArgumentException("Stream code must be 1–20 letters or digits");
        }
    }
}
