package com.schoolmanagement.identity.domain.repository;

import com.schoolmanagement.identity.domain.model.Role;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends JpaRepository<Role, UUID> {

    @EntityGraph(attributePaths = "permissions")
    List<Role> findBySchoolIdOrderByNameAsc(UUID schoolId);

    @EntityGraph(attributePaths = "permissions")
    Optional<Role> findByIdAndSchoolId(UUID id, UUID schoolId);

    @EntityGraph(attributePaths = "permissions")
    List<Role> findBySchoolIdAndIdIn(UUID schoolId, Collection<UUID> ids);

    @EntityGraph(attributePaths = "permissions")
    List<Role> findBySchoolIdAndNameIn(UUID schoolId, Collection<String> names);

    boolean existsBySchoolIdAndNameIgnoreCase(UUID schoolId, String name);

    boolean existsBySchoolIdAndNameIgnoreCaseAndIdNot(UUID schoolId, String name, UUID id);

    /** The system role holding SYSTEM_ADMINISTRATION (Super Administrator). */
    @Query("""
            select r from Role r join r.permissions p
            where r.schoolId is null and p.code = 'SYSTEM_ADMINISTRATION'
            """)
    List<Role> findSystemAdministrationRoles();

    @Query("select count(u) from User u join u.roles r where r.id = :roleId")
    long countUsersWithRole(UUID roleId);
}
