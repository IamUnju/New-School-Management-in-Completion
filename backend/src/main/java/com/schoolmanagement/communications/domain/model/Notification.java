package com.schoolmanagement.communications.domain.model;

import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One message in the outbox, with its recipients. {@code sourceId} (e.g. the invoice or payment id) together with
 * the notification type makes queueing idempotent: an event delivered twice queues the message once.
 */
@Entity
@Table(schema = "communications", name = "notifications")
@AttributeOverride(name = "id", column = @Column(name = "notification_id"))
@Getter
public class Notification extends TenantOwnedEntity {

    @Column(name = "title")
    private String title;

    @Column(name = "message", nullable = false, updatable = false)
    private String message;

    @Column(name = "notification_type", nullable = false, updatable = false)
    private String type;

    @Column(name = "source_id", updatable = false)
    private UUID sourceId;

    @Column(name = "channel", nullable = false, updatable = false)
    private String channel;

    @Column(name = "language_code", nullable = false, updatable = false)
    private String languageCode;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @OneToMany(mappedBy = "notification", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<NotificationRecipient> recipients = new ArrayList<>();

    protected Notification() {
    }

    public Notification(String type, UUID sourceId, String channel, String languageCode, String title, String message) {
        this.type = type;
        this.sourceId = sourceId;
        this.channel = channel;
        this.languageCode = languageCode;
        this.title = title;
        this.message = message;
    }

    @PrePersist
    void prePersistNotification() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
    }

    public NotificationRecipient addRecipient(UUID userId, String phone, String name, OffsetDateTime dueAt) {
        NotificationRecipient recipient = new NotificationRecipient(this, userId, phone, name, dueAt);
        recipients.add(recipient);
        return recipient;
    }
}
