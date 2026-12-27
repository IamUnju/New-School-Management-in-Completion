package com.schoolmanagement.events.domain.repository;

import com.schoolmanagement.events.domain.model.SchoolEvent;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface SchoolEventRepository extends JpaRepository<SchoolEvent, UUID> {

    /** Events overlapping [from, to). */
    @EntityGraph(attributePaths = "audiences")
    @Query("""
            select distinct e from SchoolEvent e
            where e.start < :to and coalesce(e.end, e.start) >= :from
            order by e.start
            """)
    List<SchoolEvent> findOverlapping(@Param("from") OffsetDateTime from, @Param("to") OffsetDateTime to);

    @EntityGraph(attributePaths = "audiences")
    @Query("select e from SchoolEvent e where e.id = :id")
    Optional<SchoolEvent> findDetailed(@Param("id") UUID id);
}
