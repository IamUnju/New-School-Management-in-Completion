package com.schoolmanagement.students.application.port;

import java.util.Optional;
import java.util.UUID;

/** Staff records (implemented with the HR module's public API). */
public interface StaffPort {

    /** The employee linked to a login account, if any. */
    Optional<UUID> employeeIdOfUser(UUID userId);
}
