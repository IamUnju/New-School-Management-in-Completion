package com.schoolmanagement.communications.domain.repository;

import com.schoolmanagement.communications.domain.model.NotificationRecipient;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Recipients are checked through their notification's school (passed explicitly). */
public interface NotificationRecipientRepository extends JpaRepository<NotificationRecipient, UUID> {

    @Query("""
            select r from NotificationRecipient r join fetch r.notification n
            where n.schoolId = :schoolId and r.status = 'QUEUED' and r.nextAttemptAt <= :now
            order by r.nextAttemptAt
            """)
    List<NotificationRecipient> findDue(@Param("schoolId") UUID schoolId, @Param("now") OffsetDateTime now, Pageable pageable);

    @Query("select r from NotificationRecipient r join fetch r.notification n where r.id = :id and n.schoolId = :schoolId")
    java.util.Optional<NotificationRecipient> findInSchool(@Param("id") UUID id, @Param("schoolId") UUID schoolId);
}
