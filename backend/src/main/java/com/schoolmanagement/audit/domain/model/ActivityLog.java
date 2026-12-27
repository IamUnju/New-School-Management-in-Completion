package com.schoolmanagement.audit.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Read model of audit.activity_logs. Rows are written with JDBC by {@code AuditWriter} and never changed. */
@Entity
@Immutable
@Table(schema = "audit", name = "activity_logs")
@AttributeOverride(name = "id", column = @Column(name = "log_id"))
@Getter
public class ActivityLog extends BaseEntity {

    @Column(name = "school_id")
    private UUID schoolId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "action", nullable = false)
    private String action;

    @Column(name = "module_name", nullable = false)
    private String moduleName;

    @Column(name = "entity_type")
    private String entityType;

    @Column(name = "entity_id")
    private UUID entityId;

    @Column(name = "ip_address")
    private String ipAddress;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @OneToOne(mappedBy = "activityLog")
    private RecordChange change;

    protected ActivityLog() {
    }
}
