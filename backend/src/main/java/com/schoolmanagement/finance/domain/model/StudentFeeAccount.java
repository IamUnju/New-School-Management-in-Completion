package com.schoolmanagement.finance.domain.model;

import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.UUID;

/**
 * One per student. The control number is permanent and is the payment reference for mobile money and bank.
 * Payments and allocations lock this row (SELECT ... FOR UPDATE) so they never run twice at the same time.
 */
@Entity
@Table(schema = "finance", name = "student_fee_accounts")
@AttributeOverride(name = "id", column = @Column(name = "account_id"))
@Getter
public class StudentFeeAccount extends TenantOwnedEntity {

    @Column(name = "student_id", nullable = false, updatable = false, unique = true)
    private UUID studentId;

    @Column(name = "currency_code", nullable = false)
    private String currencyCode;

    @Column(name = "control_number", updatable = false, unique = true)
    private String controlNumber;

    @Column(name = "account_status", nullable = false)
    private String status;

    protected StudentFeeAccount() {
    }

    public StudentFeeAccount(UUID studentId, String currencyCode, String controlNumber) {
        this.studentId = studentId;
        this.currencyCode = currencyCode;
        this.controlNumber = controlNumber;
        this.status = "ACTIVE";
    }
}
