package com.schoolmanagement.identity;

import java.util.Optional;
import java.util.UUID;

/**
 * Service-provider interface: identity needs to know a school's name and whether it is active
 * (suspended schools cannot sign in). Implemented by the core module, so identity never depends on core.
 */
public interface IdentitySchoolDirectory {

    Optional<SchoolEntry> findSchool(UUID schoolId);

    record SchoolEntry(UUID schoolId, String schoolCode, String schoolName, boolean active) {
    }
}
