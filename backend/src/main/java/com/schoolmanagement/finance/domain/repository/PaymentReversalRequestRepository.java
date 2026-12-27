package com.schoolmanagement.finance.domain.repository;

import com.schoolmanagement.finance.domain.model.PaymentReversalRequest;
import com.schoolmanagement.finance.domain.model.ReversalRequestStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface PaymentReversalRequestRepository extends JpaRepository<PaymentReversalRequest, UUID> {

    @EntityGraph(attributePaths = {"payment", "payment.receipt"})
    @Query("select r from PaymentReversalRequest r where (:status is null or r.status = :status) order by r.requestedAt desc")
    List<PaymentReversalRequest> findByStatus(@Param("status") ReversalRequestStatus status);

    boolean existsByPaymentIdAndStatus(UUID paymentId, ReversalRequestStatus status);

    /** Which of the payments have a request in the status (one query for a whole list, not one per payment). */
    @Query("select distinct r.payment.id from PaymentReversalRequest r where r.payment.id in :paymentIds and r.status = :status")
    java.util.Set<UUID> findPaymentIdsWithStatus(@Param("paymentIds") java.util.Collection<UUID> paymentIds,
                                                @Param("status") ReversalRequestStatus status);

    List<PaymentReversalRequest> findByPaymentIdOrderByRequestedAtDesc(UUID paymentId);
}
