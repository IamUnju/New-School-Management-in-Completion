package com.schoolmanagement.communications.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.UUID;

/** One delivery attempt and the provider's answer. */
@Entity
@Table(schema = "communications", name = "notification_logs")
@AttributeOverride(name = "id", column = @Column(name = "log_id"))
@Getter
public class NotificationLog extends BaseEntity {

    @Column(name = "recipient_id", nullable = false, updatable = false)
    private UUID recipientId;

    @Column(name = "channel", nullable = false, updatable = false)
    private String channel;

    @Column(name = "provider_reference", updatable = false)
    private String providerReference;

    @Column(name = "status", nullable = false, updatable = false)
    private String status;

    @Column(name = "sent_at", nullable = false, updatable = false)
    private OffsetDateTime sentAt;

    protected NotificationLog() {
    }

    public NotificationLog(UUID recipientId, String channel, String providerReference, String status, OffsetDateTime at) {
        this.recipientId = recipientId;
        this.channel = channel;
        this.providerReference = providerReference;
        this.status = status;
        this.sentAt = at;
    }
}
