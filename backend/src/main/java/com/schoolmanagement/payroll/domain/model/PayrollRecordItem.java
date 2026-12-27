package com.schoolmanagement.payroll.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.UUID;

/** One line of a payslip (snapshot of the component's code, name and type). */
@Entity
@Table(schema = "payroll", name = "payroll_record_items")
@AttributeOverride(name = "id", column = @Column(name = "item_id"))
@Getter
public class PayrollRecordItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payroll_record_id", nullable = false, updatable = false)
    private PayrollRecord record;

    @Column(name = "component_id", nullable = false, updatable = false)
    private UUID componentId;

    @Column(name = "component_code")
    private String code;

    @Column(name = "component_name")
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "component_type")
    private ComponentType type;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "sort_order", nullable = false)
    private short sortOrder;

    protected PayrollRecordItem() {
    }

    PayrollRecordItem(PayrollRecord record, UUID componentId, String code, String name, ComponentType type, BigDecimal amount,
                      int sortOrder) {
        this.record = record;
        this.componentId = componentId;
        this.code = code;
        this.name = name;
        this.type = type;
        this.amount = amount;
        this.sortOrder = (short) sortOrder;
    }
}
