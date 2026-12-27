package com.schoolmanagement.finance.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;

/** The receipt of a confirmed payment. The PDF is rendered on request from the payment (file_url stays empty). */
@Entity
@Table(schema = "finance", name = "payment_receipts")
@AttributeOverride(name = "id", column = @Column(name = "receipt_id"))
@Getter
public class PaymentReceipt extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, updatable = false)
    private Payment payment;

    @Column(name = "receipt_number", nullable = false, updatable = false)
    private String receiptNumber;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private OffsetDateTime issuedAt;

    @Column(name = "file_url")
    private String fileUrl;

    protected PaymentReceipt() {
    }

    PaymentReceipt(Payment payment, String receiptNumber, OffsetDateTime issuedAt) {
        this.payment = payment;
        this.receiptNumber = receiptNumber;
        this.issuedAt = issuedAt;
    }
}
