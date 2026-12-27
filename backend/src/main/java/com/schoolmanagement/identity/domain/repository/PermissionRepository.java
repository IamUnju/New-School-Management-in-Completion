package com.schoolmanagement.identity.domain.repository;

import com.schoolmanagement.identity.domain.model.Permission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface PermissionRepository extends JpaRepository<Permission, UUID> {

    List<Permission> findByCodeIn(Collection<String> codes);

    List<Permission> findAllByOrderByModuleNameAscCodeAsc();

    @Query("select p.code from Permission p")
    Set<String> findAllCodes();

    @Query("select p from Permission p where p.moduleName not in :excludedModules")
    List<Permission> findAllExcludingModules(Collection<String> excludedModules);
}
