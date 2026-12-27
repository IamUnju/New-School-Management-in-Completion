package com.schoolmanagement.shared.security.tenant;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;

/**
 * Holds the school (tenant) of the current request or job thread.
 * Set from the JWT by {@link TenantResolutionFilter}; propagated to async threads by the
 * task decorator in AsyncConfig; set explicitly per school by scheduled jobs.
 */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT_SCHOOL = new ThreadLocal<>();

    private TenantContext() {
    }

    public static Optional<UUID> currentSchoolId() {
        return Optional.ofNullable(CURRENT_SCHOOL.get());
    }

    public static UUID requireSchoolId() {
        UUID schoolId = CURRENT_SCHOOL.get();
        if (schoolId == null) {
            throw new MissingTenantException();
        }
        return schoolId;
    }

    public static void setSchoolId(UUID schoolId) {
        if (schoolId == null) {
            CURRENT_SCHOOL.remove();
        } else {
            CURRENT_SCHOOL.set(schoolId);
        }
    }

    public static void clear() {
        CURRENT_SCHOOL.remove();
    }

    /** Runs the action as the given school and restores the previous tenant afterwards. */
    public static <T> T callAsSchool(UUID schoolId, Callable<T> action) {
        UUID previous = CURRENT_SCHOOL.get();
        setSchoolId(schoolId);
        try {
            return action.call();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        } finally {
            setSchoolId(previous);
        }
    }

    public static void runAsSchool(UUID schoolId, Runnable action) {
        callAsSchool(schoolId, () -> {
            action.run();
            return null;
        });
    }
}
