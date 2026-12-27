package com.schoolmanagement.shared.security.tenant;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Hibernate filter restricting school-owned entities to the current school.
 * The filter is auto-enabled for every session; its parameter is resolved from {@link TenantContext}
 * at query time. When no school is selected the nil UUID is used, so the query matches nothing:
 * missing tenant context fails closed, never open.
 */
public final class TenantFilter {

    public static final String NAME = "tenantFilter";
    public static final String PARAMETER = "schoolId";
    public static final UUID NO_SCHOOL = new UUID(0L, 0L);

    private TenantFilter() {
    }

    /** Instantiated by Hibernate (no-arg constructor) to supply the filter parameter. */
    public static final class CurrentSchoolResolver implements Supplier<UUID> {

        @Override
        public UUID get() {
            return TenantContext.currentSchoolId().orElse(NO_SCHOOL);
        }
    }
}
