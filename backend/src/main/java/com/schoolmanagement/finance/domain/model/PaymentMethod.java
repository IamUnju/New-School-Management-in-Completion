package com.schoolmanagement.finance.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

/** Global reference data (seeded by migration V20): Cash, Bank deposit, M-Pesa, Mixx by Yas, Airtel Money ... */
@Entity
@Table(schema = "finance", name = "payment_methods")
@AttributeOverride(name = "id", column = @Column(name = "payment_method_id"))
@Getter
public class PaymentMethod extends BaseEntity {

    @Column(name = "method_code", nullable = false, updatable = false)
    private String code;

    @Column(name = "method_name", nullable = false)
    private String name;

    @Column(name = "provider")
    private String provider;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "manual_entry", nullable = false)
    private boolean manualEntry;

    protected PaymentMethod() {
    }

    public boolean isCash() {
        return "CASH".equals(code);
    }
}
