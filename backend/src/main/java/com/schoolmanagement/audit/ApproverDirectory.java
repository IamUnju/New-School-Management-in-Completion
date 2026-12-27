package com.schoolmanagement.audit;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Port to the identity module (implemented there, so audit does not depend on identity): who holds which role.
 */
public interface ApproverDirectory {

    Set<UUID> roleIdsOf(UUID userId);

    Optional<UUID> roleIdByName(UUID schoolId, String roleName);

    Map<UUID, String> roleNames(Collection<UUID> roleIds);

    Optional<String> userName(UUID userId);

    List<RoleRef> schoolRoles(UUID schoolId);

    record RoleRef(UUID id, String name) {
    }
}
