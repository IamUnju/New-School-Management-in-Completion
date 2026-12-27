package com.schoolmanagement.audit.domain.repository;

import com.schoolmanagement.audit.domain.model.ActivityLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, UUID> {

    /** Activity of one school; every filter is optional (null = no restriction). */
    @EntityGraph(attributePaths = "change")
    @Query("""
            select a from ActivityLog a
            where a.schoolId = :schoolId
              and (:moduleName is null or a.moduleName = :moduleName)
              and (:entityType is null or a.entityType = :entityType)
              and (:entityId is null or a.entityId = :entityId)
              and (:userId is null or a.userId = :userId)
              and (:action is null or a.action = :action)
              and a.createdAt >= coalesce(:from, a.createdAt)
              and a.createdAt <= coalesce(:to, a.createdAt)
            """)
    Page<ActivityLog> search(@Param("schoolId") UUID schoolId,
                             @Param("moduleName") String moduleName,
                             @Param("entityType") String entityType,
                             @Param("entityId") UUID entityId,
                             @Param("userId") UUID userId,
                             @Param("action") String action,
                             @Param("from") OffsetDateTime from,
                             @Param("to") OffsetDateTime to,
                             Pageable pageable);
}
