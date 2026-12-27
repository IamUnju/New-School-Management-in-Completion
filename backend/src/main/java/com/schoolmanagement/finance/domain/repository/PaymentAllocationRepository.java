package com.schoolmanagement.finance.domain.repository;

import com.schoolmanagement.finance.domain.model.PaymentAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Allocations are reached through their payment (tenant-filtered). */
public interface PaymentAllocationRepository extends JpaRepository<PaymentAllocation, UUID> {

    interface InvoicePaid {
        UUID getInvoiceId();

        BigDecimal getPaid();
    }

    @Query("""
            select a.invoice.id as invoiceId, sum(a.amount) as paid from PaymentAllocation a
            where a.invoice.id in :invoiceIds and a.payment.status = 'CONFIRMED'
            group by a.invoice.id
            """)
    List<InvoicePaid> confirmedPaidByInvoice(@Param("invoiceIds") Collection<UUID> invoiceIds);

    @Query("select count(a) > 0 from PaymentAllocation a where a.invoice.id = :invoiceId and a.payment.status = 'CONFIRMED'")
    boolean invoiceHasConfirmedAllocations(@Param("invoiceId") UUID invoiceId);
}
