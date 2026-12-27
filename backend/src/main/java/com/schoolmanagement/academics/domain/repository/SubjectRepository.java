package com.schoolmanagement.academics.domain.repository;

import com.schoolmanagement.academics.domain.model.Subject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface SubjectRepository extends JpaRepository<Subject, UUID> {

    List<Subject> findAllByOrderByNameAsc();

    Optional<Subject> findByCode(String code);

    boolean existsByCode(String code);

    List<Subject> findByIdIn(Collection<UUID> ids);
}
