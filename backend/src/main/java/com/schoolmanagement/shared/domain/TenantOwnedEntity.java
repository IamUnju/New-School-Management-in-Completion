package com.schoolmanagement.shared.domain;

import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.shared.security.tenant.TenantFilter;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

import java.util.UUID;

/**
 * Base class for school-owned tables (those with a {@code school_id} column).
 * The Hibernate tenant filter is enabled automatically on every session and restricts every query
 * (including load by id) to the current school; the school is
 * stamped automatically from the {@link TenantContext} when the entity is persisted.
 * Child tables without {@code school_id} are checked through their parent aggregate.
 */
@MappedSuperclass
@FilterDef(name = TenantFilter.NAME,
        parameters = @ParamDef(name = TenantFilter.PARAMETER, type = UUID.class,
                resolver = TenantFilter.CurrentSchoolResolver.class),
        defaultCondition = "school_id = :" + TenantFilter.PARAMETER,
        autoEnabled = true,
        applyToLoadByKey = true)
@Filter(name = TenantFilter.NAME)
public abstract class TenantOwnedEntity extends BaseEntity implements SchoolScoped {

    @Column(name = "school_id", nullable = false, updatable = false)
    private UUID schoolId;

    @PrePersist
    void prePersistTenant() {
        if (schoolId == null) {
            schoolId = TenantContext.requireSchoolId();
        }
    }

    public UUID getSchoolId() {
        return schoolId;
    }

    @Override
    public UUID owningSchoolId() {
        return schoolId;
    }

    protected void setSchoolId(UUID schoolId) {
        this.schoolId = schoolId;
    }
}
