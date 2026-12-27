package com.schoolmanagement.audit.domain.repository;

import com.schoolmanagement.audit.domain.model.ApprovalRequest;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, UUID> {

    @EntityGraph(attributePaths = {"workflow", "workflow.steps"})
    @Query("""
            select r from ApprovalRequest r
            where r.workflow.name = :workflow and r.entityType = :entityType and r.entityId = :entityId
            order by r.createdAt desc
            """)
    List<ApprovalRequest> findOfEntity(@Param("workflow") String workflow, @Param("entityType") String entityType,
                                       @Param("entityId") UUID entityId);

    /** SELECT ... FOR UPDATE: two people deciding the same step never both pass. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ApprovalRequest r where r.id = :id")
    Optional<ApprovalRequest> lock(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"workflow", "workflow.steps"})
    @Query("select r from ApprovalRequest r where r.id = :id")
    Optional<ApprovalRequest> findDetailed(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"workflow", "workflow.steps"})
    @Query("select r from ApprovalRequest r where (:status is null or r.status = :status) order by r.createdAt desc")
    Page<ApprovalRequest> search(@Param("status") String status, Pageable pageable);

    @EntityGraph(attributePaths = {"workflow", "workflow.steps"})
    @Query("select r from ApprovalRequest r where r.status = 'PENDING' order by r.createdAt")
    List<ApprovalRequest> findPending();
}
