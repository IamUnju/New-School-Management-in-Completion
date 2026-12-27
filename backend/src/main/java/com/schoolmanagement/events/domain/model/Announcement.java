package com.schoolmanagement.events.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A notice for an audience. Draft until published; visible until it expires. Optionally sent by SMS when published. */
@Entity
@Table(schema = "events", name = "announcements")
@AttributeOverride(name = "id", column = @Column(name = "announcement_id"))
@AuditedEntity
@Getter
public class Announcement extends TenantOwnedEntity {

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "content", nullable = false)
    private String content;

    @Column(name = "published_at")
    private OffsetDateTime publishedAt;

    @Column(name = "expires_at")
    private OffsetDateTime expiresAt;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(name = "send_sms", nullable = false)
    private boolean sendSms;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @OneToMany(mappedBy = "announcement", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AnnouncementAudience> audiences = new ArrayList<>();

    protected Announcement() {
    }

    public Announcement(UUID createdBy, OffsetDateTime now) {
        this.createdBy = createdBy;
        this.createdAt = now;
    }

    public void describe(String title, String content, OffsetDateTime expiresAt, boolean sendSms, List<Audience> newAudiences) {
        if (published()) {
            throw new BusinessRuleViolationException("ANNOUNCEMENT_PUBLISHED", "A published announcement cannot be changed.");
        }
        if (newAudiences == null || newAudiences.isEmpty()) {
            throw new BusinessRuleViolationException("AUDIENCE", "Choose at least one audience.");
        }
        this.title = title.trim();
        this.content = content.trim();
        this.expiresAt = expiresAt;
        this.sendSms = sendSms;
        audiences.clear();
        newAudiences.stream().distinct().forEach(a -> audiences.add(new AnnouncementAudience(this, a)));
    }

    public void publish(OffsetDateTime at) {
        if (published()) {
            throw new BusinessRuleViolationException("ANNOUNCEMENT_PUBLISHED", "The announcement is already published.");
        }
        if (expiresAt != null && !expiresAt.isAfter(at)) {
            throw new BusinessRuleViolationException("ANNOUNCEMENT_EXPIRED", "The expiry date has already passed.");
        }
        publishedAt = at;
    }

    /** Takes a published announcement down at once. */
    public void withdraw(OffsetDateTime at) {
        if (!published()) {
            throw new BusinessRuleViolationException("ANNOUNCEMENT_DRAFT", "The announcement is not published.");
        }
        expiresAt = at;
    }

    public boolean published() {
        return publishedAt != null;
    }

    public boolean activeAt(OffsetDateTime at) {
        return published() && !publishedAt.isAfter(at) && (expiresAt == null || expiresAt.isAfter(at));
    }

    public List<Audience> audienceList() {
        return audiences.stream().map(AnnouncementAudience::toAudience).toList();
    }
}
