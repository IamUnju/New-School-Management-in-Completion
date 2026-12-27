package com.schoolmanagement.communications.domain.repository;

import com.schoolmanagement.communications.domain.model.NotificationTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/** Not tenant-filtered: always pass the school. */
public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplate, UUID> {

    /** The school's own templates and the system defaults (school first). */
    @Query("""
            select t from NotificationTemplate t
            where (t.schoolId = :schoolId or t.schoolId is null)
            order by t.name, t.channel, t.languageCode, t.schoolId nulls last
            """)
    List<NotificationTemplate> findVisible(@Param("schoolId") UUID schoolId);

    @Query("""
            select t from NotificationTemplate t
            where (t.schoolId = :schoolId or t.schoolId is null) and t.name = :name and t.channel = :channel
            order by t.schoolId nulls last
            """)
    List<NotificationTemplate> findCandidates(@Param("schoolId") UUID schoolId, @Param("name") String name,
                                              @Param("channel") String channel);
}
