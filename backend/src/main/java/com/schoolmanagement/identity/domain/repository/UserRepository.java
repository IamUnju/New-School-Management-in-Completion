package com.schoolmanagement.identity.domain.repository;

import com.schoolmanagement.identity.domain.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Users are not tenant-filtered by Hibernate (sign-in happens before a school is known, and Super
 * Administrators have no school), so every school-facing query here takes the school id explicitly.
 */
public interface UserRepository extends JpaRepository<User, UUID> {

    @EntityGraph(attributePaths = {"profile", "roles", "roles.permissions"})
    @Query("select u from User u where lower(u.username) = lower(:identifier) or lower(u.email) = lower(:identifier)")
    Optional<User> findByLoginIdentifier(@Param("identifier") String identifier);

    @EntityGraph(attributePaths = {"profile", "roles", "roles.permissions"})
    @Query("select u from User u where u.id = :id")
    Optional<User> findWithAuthorities(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"profile", "roles", "roles.permissions"})
    List<User> findByPhoneAndActiveTrue(String phone);

    @EntityGraph(attributePaths = {"profile", "roles"})
    Optional<User> findByIdAndSchoolId(UUID id, UUID schoolId);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, UUID id);

    @Query("select count(u) > 0 from User u join u.roles r join r.permissions p "
            + "where u.schoolId is null and p.code = 'SYSTEM_ADMINISTRATION'")
    boolean existsSuperAdministrator();

    @EntityGraph(attributePaths = {"profile", "roles"})
    @Query(value = """
            select distinct u from User u left join u.profile pr
            where u.schoolId = :schoolId
              and (:active is null or u.active = :active)
              and (:roleId is null or exists (select 1 from User u2 join u2.roles r where u2 = u and r.id = :roleId))
              and (:q is null
                   or lower(u.username) like :q or lower(u.email) like :q or u.phone like :q
                   or lower(pr.firstName) like :q or lower(pr.lastName) like :q)
            """,
            countQuery = """
            select count(distinct u) from User u left join u.profile pr
            where u.schoolId = :schoolId
              and (:active is null or u.active = :active)
              and (:roleId is null or exists (select 1 from User u2 join u2.roles r where u2 = u and r.id = :roleId))
              and (:q is null
                   or lower(u.username) like :q or lower(u.email) like :q or u.phone like :q
                   or lower(pr.firstName) like :q or lower(pr.lastName) like :q)
            """)
    Page<User> search(@Param("schoolId") UUID schoolId, @Param("q") String likePattern,
                      @Param("active") Boolean active, @Param("roleId") UUID roleId, Pageable pageable);
}
