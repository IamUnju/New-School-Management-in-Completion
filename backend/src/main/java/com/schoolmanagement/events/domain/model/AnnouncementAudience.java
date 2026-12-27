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

@Entity
@Table(schema = "events", name = "announcement_audiences")
@AttributeOverride(name = "id", column = @Column(name = "audience_id"))
@Getter
public class AnnouncementAudience extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "announcement_id", nullable = false, updatable = false)
    private Announcement announcement;

    @Enumerated(EnumType.STRING)
    @Column(name = "audience_type", nullable = false)
    private AudienceType type;

    @Column(name = "class_id")
    private UUID classId;

    @Column(name = "grade_level_id")
    private UUID gradeLevelId;

    protected AnnouncementAudience() {
    }

    AnnouncementAudience(Announcement announcement, Audience audience) {
        this.announcement = announcement;
        this.type = audience.type();
        this.classId = audience.classId();
        this.gradeLevelId = audience.gradeLevelId();
    }

    public Audience toAudience() {
        return new Audience(type, classId, gradeLevelId);
    }
}
