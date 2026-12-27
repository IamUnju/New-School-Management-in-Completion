package com.schoolmanagement.payroll.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;

/** A component in a salary structure, with an optional default amount. */
@Entity
@Table(schema = "payroll", name = "salary_structure_components")
@AttributeOverride(name = "id", column = @Column(name = "structure_component_id"))
@Getter
public class StructureComponent extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "salary_structure_id", nullable = false, updatable = false)
    private SalaryStructure structure;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "component_id", nullable = false, updatable = false)
    private SalaryComponent component;

    @Column(name = "default_amount")
    private BigDecimal defaultAmount;

    protected StructureComponent() {
    }

    StructureComponent(SalaryStructure structure, SalaryComponent component, BigDecimal defaultAmount) {
        this.structure = structure;
        this.component = component;
        this.defaultAmount = defaultAmount;
    }

    void change(BigDecimal amount) {
        this.defaultAmount = amount;
    }
}
