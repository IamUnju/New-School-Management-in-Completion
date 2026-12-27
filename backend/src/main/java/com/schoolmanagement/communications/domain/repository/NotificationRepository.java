package com.schoolmanagement.communications.domain.repository;

import com.schoolmanagement.communications.domain.model.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

/** Tenant-filtered. */
public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    boolean existsByTypeAndSourceId(String type, UUID sourceId);

    @EntityGraph(attributePaths = "recipients")
    @Query("""
            select n from Notification n
            where (:type is null or n.type = :type)
              and (:q = '' or lower(n.message) like :q)
              and (:status is null or exists (select r from NotificationRecipient r where r.notification = n
                                              and r.status = :status))
            """)
    Page<Notification> search(@Param("type") String type, @Param("status") com.schoolmanagement.communications.domain.model.DeliveryStatus status,
                              @Param("q") String likeOrEmpty, Pageable pageable);
}
