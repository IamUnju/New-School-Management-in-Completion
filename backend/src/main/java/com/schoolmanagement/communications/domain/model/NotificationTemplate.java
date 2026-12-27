package com.schoolmanagement.communications.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.UUID;

/**
 * A message template with {{placeholders}}. school_id NULL = the system default (seeded by migration V20); a school
 * overrides it with its own row of the same name, channel and language. Not tenant-filtered (system rows are
 * shared): repositories always pass the school explicitly.
 */
@Entity
@Table(schema = "communications", name = "notification_templates")
@AttributeOverride(name = "id", column = @Column(name = "template_id"))
@AuditedEntity
@Getter
public class NotificationTemplate extends BaseEntity {

    @Column(name = "school_id", updatable = false)
    private UUID schoolId;

    @Column(name = "template_name", nullable = false, updatable = false)
    private String name;

    @Column(name = "channel", nullable = false, updatable = false)
    private String channel;

    @Column(name = "language_code", nullable = false, updatable = false)
    private String languageCode;

    @Column(name = "subject")
    private String subject;

    @Column(name = "message_body", nullable = false)
    private String body;

    protected NotificationTemplate() {
    }

    public NotificationTemplate(UUID schoolId, String name, String channel, String languageCode, String subject, String body) {
        this.schoolId = schoolId;
        this.name = name;
        this.channel = channel;
        this.languageCode = languageCode;
        change(subject, body);
    }

    public void change(String newSubject, String newBody) {
        if (newBody == null || newBody.isBlank() || newBody.length() > 1000) {
            throw new BusinessRuleViolationException("BODY_REQUIRED", "The message is required (max 1000 characters).");
        }
        this.subject = newSubject == null || newSubject.isBlank() ? null : newSubject.trim();
        this.body = newBody.trim();
    }

    public boolean isSystemDefault() {
        return schoolId == null;
    }
}
