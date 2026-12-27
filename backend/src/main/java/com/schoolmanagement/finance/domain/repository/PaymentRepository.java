package com.schoolmanagement.finance.domain.repository;

import com.schoolmanagement.finance.domain.model.Payment;
import com.schoolmanagement.finance.domain.model.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    @EntityGraph(attributePaths = {"allocations", "allocations.invoice", "receipt", "reversal"})
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findDetailed(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"allocations", "allocations.invoice", "receipt", "reversal"})
    @Query("select p from Payment p where p.studentId = :studentId order by p.paymentDate, p.createdAt")
    List<Payment> findByStudent(@Param("studentId") UUID studentId);

    @EntityGraph(attributePaths = {"allocations", "allocations.invoice", "receipt"})
    @Query("select p from Payment p where p.studentId = :studentId and p.status = 'CONFIRMED' order by p.paymentDate, p.createdAt")
    List<Payment> findConfirmedOfStudent(@Param("studentId") UUID studentId);

    // receipt and reversal are the inverse side of one-to-one links: Hibernate cannot load them lazily, so they are
    // fetched with the page (otherwise one extra query per payment)
    @EntityGraph(attributePaths = {"receipt", "reversal"})
    @Query("""
            select p from Payment p
            where (:status is null or p.status = :status)
              and (:methodId is null or p.method.id = :methodId)
              and p.paymentDate >= :from and p.paymentDate < :to
              and (:noStudentFilter = true or p.studentId in :studentIds)
              and (:q = '' or lower(p.reference) like :q or lower(p.payerName) like :q or p.payerPhone like :q
                   or exists (select r from PaymentReceipt r where r.payment = p and lower(r.receiptNumber) like :q))
            """)
    Page<Payment> search(@Param("status") PaymentStatus status, @Param("methodId") UUID methodId,
                         @Param("from") OffsetDateTime from, @Param("to") OffsetDateTime to,
                         @Param("noStudentFilter") boolean noStudentFilter, @Param("studentIds") Collection<UUID> studentIds,
                         @Param("q") String likeOrEmpty, Pageable pageable);

    boolean existsByMethodIdAndReference(UUID methodId, String reference);

    /** Idempotency for callbacks: unique (payment_method_id, payment_reference). */
    Optional<Payment> findByMethodIdAndReference(UUID methodId, String reference);
}
