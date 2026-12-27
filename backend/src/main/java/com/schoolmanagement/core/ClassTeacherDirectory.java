package com.schoolmanagement.core;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Lookup of staff who can be class teachers, implemented by the HR module (core must not depend on HR).
 * Works on the current school.
 */
public interface ClassTeacherDirectory {

    Optional<TeacherEntry> findTeacher(UUID employeeId);

    /** Display names of the given employees (missing ids are left out). */
    Map<UUID, String> names(Collection<UUID> employeeIds);

    record TeacherEntry(UUID employeeId, String fullName, boolean active) {
    }
}
