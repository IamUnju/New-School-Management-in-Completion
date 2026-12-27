package com.schoolmanagement.finance.domain.repository;

import com.schoolmanagement.finance.domain.model.StudentScholarship;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface StudentScholarshipRepository extends JpaRepository<StudentScholarship, UUID> {

    List<StudentScholarship> findByStudentIdOrderByEffectiveFromDesc(UUID studentId);

    List<StudentScholarship> findByStudentIdIn(Collection<UUID> studentIds);

    long countByScholarshipId(UUID scholarshipId);
}
