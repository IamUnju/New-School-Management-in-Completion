package com.schoolmanagement.hr.domain.repository;

import com.schoolmanagement.hr.domain.model.JobPosition;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface JobPositionRepository extends JpaRepository<JobPosition, UUID> {

    @EntityGraph(attributePaths = "department")
    List<JobPosition> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    long countByDepartmentId(UUID departmentId);
}
