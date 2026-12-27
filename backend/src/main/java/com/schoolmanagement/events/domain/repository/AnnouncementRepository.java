package com.schoolmanagement.events.domain.repository;

import com.schoolmanagement.events.domain.model.Announcement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface AnnouncementRepository extends JpaRepository<Announcement, UUID> {

    @Query("select a from Announcement a")
    Page<Announcement> findPage(Pageable pageable);

    @EntityGraph(attributePaths = "audiences")
    @Query("select a from Announcement a where a.id = :id")
    Optional<Announcement> findDetailed(@Param("id") UUID id);

    @EntityGraph(attributePaths = "audiences")
    @Query("""
            select distinct a from Announcement a
            where a.publishedAt is not null and a.publishedAt <= :now and (a.expiresAt is null or a.expiresAt > :now)
            order by a.publishedAt desc
            """)
    List<Announcement> findActive(@Param("now") OffsetDateTime now);
}
