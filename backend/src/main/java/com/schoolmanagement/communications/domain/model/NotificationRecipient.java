package com.schoolmanagement.communications.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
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

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One person a notification goes to. QUEUED until sent; a failed attempt is retried with exponential backoff
 * (1, 2, 4, 8 ... minutes) until the maximum number of attempts, then FAILED.
 */
@Entity
@Table(schema = "communications", name = "notification_recipients")
@AttributeOverride(name = "id", column = @Column(name = "recipient_id"))
@Getter
public class NotificationRecipient extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "notification_id", nullable = false, updatable = false)
    private Notification notification;

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Column(name = "phone", updatable = false)
    private String phone;

    @Column(name = "recipient_name", updatable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false)
    private DeliveryStatus status;

    @Column(name = "attempts", nullable = false)
    private short attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private OffsetDateTime nextAttemptAt;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "sent_at")
    private OffsetDateTime sentAt;

    @Column(name = "read_at")
    private OffsetDateTime readAt;

    protected NotificationRecipient() {
    }

    NotificationRecipient(Notification notification, UUID userId, String phone, String name, OffsetDateTime dueAt) {
        this.notification = notification;
        this.userId = userId;
        this.phone = phone;
        this.name = name;
        this.status = DeliveryStatus.QUEUED;
        this.nextAttemptAt = dueAt;
    }

    public void markSent(OffsetDateTime at) {
        attempts++;
        status = DeliveryStatus.SENT;
        sentAt = at;
        lastError = null;
    }

    /** Records a failed attempt: retried later, or FAILED after {@code maxAttempts}. */
    public void markAttemptFailed(String error, OffsetDateTime at, int maxAttempts) {
        attempts++;
        lastError = error == null ? "Unknown error" : error.length() > 500 ? error.substring(0, 500) : error;
        if (attempts >= maxAttempts) {
            status = DeliveryStatus.FAILED;
        } else {
            nextAttemptAt = at.plus(backoff(attempts));
        }
    }

    /** Puts a FAILED message back in the queue (manual retry). */
    public void requeue(OffsetDateTime at) {
        if (status == DeliveryStatus.FAILED) {
            status = DeliveryStatus.QUEUED;
            attempts = 0;
            nextAttemptAt = at;
        }
    }

    /** A recipient whose preferences turned the message off is not contacted. */
    public void skip(String reason) {
        status = DeliveryStatus.FAILED;
        lastError = reason;
    }

    static Duration backoff(int attempts) {
        return Duration.ofMinutes(1L << Math.min(attempts - 1, 10));
    }
}
