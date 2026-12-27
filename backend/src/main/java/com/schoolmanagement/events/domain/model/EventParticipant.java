package com.schoolmanagement.events.domain.model;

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

import java.util.UUID;

/** A user invited to an event, with their response or attendance. */
@Entity
@Table(schema = "events", name = "event_participants")
@AttributeOverride(name = "id", column = @Column(name = "participant_id"))
@Getter
public class EventParticipant extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false, updatable = false)
    private SchoolEvent event;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "attendance_status", nullable = false)
    private ParticipantStatus status;

    protected EventParticipant() {
    }

    EventParticipant(SchoolEvent event, UUID userId) {
        this.event = event;
        this.userId = userId;
        this.status = ParticipantStatus.INVITED;
    }

    void setStatus(ParticipantStatus status) {
        this.status = status;
    }
}
