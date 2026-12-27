package com.schoolmanagement.audit.domain.repository;

import com.schoolmanagement.audit.domain.model.ApprovalWorkflow;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface ApprovalWorkflowRepository extends JpaRepository<ApprovalWorkflow, UUID> {

    @EntityGraph(attributePaths = "steps")
    @Query("select w from ApprovalWorkflow w where w.name = :name")
    Optional<ApprovalWorkflow> findByName(@Param("name") String name);

    @EntityGraph(attributePaths = "steps")
    @Query("select w from ApprovalWorkflow w order by w.name")
    List<ApprovalWorkflow> findAllWithSteps();
}
