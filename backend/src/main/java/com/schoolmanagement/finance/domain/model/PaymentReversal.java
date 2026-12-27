package com.schoolmanagement.finance.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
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
import java.util.UUID;

/** Who reversed a payment, when and why. */
@Entity
@Table(schema = "finance", name = "payment_reversals")
@AttributeOverride(name = "id", column = @Column(name = "reversal_id"))
@AuditedEntity
@Getter
public class PaymentReversal extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, updatable = false)
    private Payment payment;

    @Column(name = "reversal_reference", nullable = false, updatable = false)
    private String reference;

    @Column(name = "reason", nullable = false, updatable = false)
    private String reason;

    @Column(name = "reversed_by", nullable = false, updatable = false)
    private UUID reversedBy;

    @Column(name = "reversed_at", nullable = false, updatable = false)
    private OffsetDateTime reversedAt;

    protected PaymentReversal() {
    }

    PaymentReversal(Payment payment, String reference, String reason, UUID reversedBy, OffsetDateTime reversedAt) {
        this.payment = payment;
        this.reference = reference;
        this.reason = reason;
        this.reversedBy = reversedBy;
        this.reversedAt = reversedAt;
    }
}
