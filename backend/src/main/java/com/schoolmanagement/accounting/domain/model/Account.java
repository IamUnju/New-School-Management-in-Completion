package com.schoolmanagement.accounting.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.UUID;

/** A ledger account of the school's chart of accounts. System accounts are used by automatic postings. */
@Entity
@Table(schema = "accounting", name = "chart_of_accounts")
@AttributeOverride(name = "id", column = @Column(name = "account_id"))
@AuditedEntity
@Getter
public class Account extends TenantOwnedEntity {

    @Column(name = "account_code", nullable = false)
    private String code;

    @Column(name = "account_name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false)
    private AccountType type;

    @Column(name = "parent_account_id")
    private UUID parentId;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "description")
    private String description;

    @Column(name = "is_system", nullable = false)
    private boolean system;

    protected Account() {
    }

    public Account(String code, String name, AccountType type, UUID parentId, String description, boolean system) {
        this.code = code.trim();
        this.name = name.trim();
        this.type = type;
        this.parentId = parentId;
        this.description = description;
        this.system = system;
        this.active = true;
    }

    /** System accounts keep their code and type (automatic postings rely on them). */
    public void update(String code, String name, AccountType type, UUID parentId, String description, boolean active) {
        if (system && (!this.code.equals(code.trim()) || this.type != type)) {
            throw new BusinessRuleViolationException("SYSTEM_ACCOUNT", "The code and type of a system account cannot change.");
        }
        if (system && !active) {
            throw new BusinessRuleViolationException("SYSTEM_ACCOUNT", "A system account cannot be deactivated.");
        }
        if (getId() != null && getId().equals(parentId)) {
            throw new BusinessRuleViolationException("ACCOUNT_PARENT", "An account cannot be its own parent.");
        }
        this.code = code.trim();
        this.name = name.trim();
        this.type = type;
        this.parentId = parentId;
        this.description = description;
        this.active = active;
    }
}
