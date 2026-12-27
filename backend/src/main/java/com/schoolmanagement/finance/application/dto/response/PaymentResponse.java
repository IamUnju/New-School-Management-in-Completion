package com.schoolmanagement.finance.application.dto.response;

import com.schoolmanagement.finance.domain.model.Payment;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** @param automatic true when the payment came from a gateway callback (no person entered it) */
public record PaymentResponse(UUID id, UUID studentId, String studentName, String admissionNumber, BigDecimal amount,
                              BigDecimal allocatedAmount, BigDecimal unallocatedAmount, OffsetDateTime paymentDate,
                              UUID paymentMethodId, String methodName, String reference, String payerName,
                              String payerPhone, String status, boolean automatic, String receiptNumber,
                              List<Allocation> allocations, Reversal reversal, boolean reversalPending) {

    public record Allocation(UUID invoiceId, String invoiceNumber, BigDecimal amount) {
    }

    public record Reversal(String reference, String reason, OffsetDateTime reversedAt) {
    }

    public static PaymentResponse from(Payment p, String studentName, String admissionNumber, boolean withAllocations,
                                       boolean reversalPending) {
        return new PaymentResponse(p.getId(), p.getStudentId(), studentName, admissionNumber, p.getAmount(),
                p.allocatedTotal(), p.unallocated(), p.getPaymentDate(), p.getMethod().getId(), p.getMethod().getName(),
                p.getReference(), p.getPayerName(), p.getPayerPhone(), p.getStatus().name(), p.getReceivedBy() == null,
                p.receipt().map(r -> r.getReceiptNumber()).orElse(null),
                withAllocations ? p.getAllocations().stream().map(a -> new Allocation(a.getInvoice().getId(),
                        a.getInvoice().getInvoiceNumber(), a.getAmount())).toList() : null,
                p.getReversal() == null ? null : new Reversal(p.getReversal().getReference(), p.getReversal().getReason(),
                        p.getReversal().getReversedAt()), reversalPending);
    }
}
