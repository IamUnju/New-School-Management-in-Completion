package com.schoolmanagement.accounting.domain.model;

import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;

import java.util.UUID;

/** Income or expense category with the ledger account it posts to. */
@MappedSuperclass
@Getter
public abstract class LedgerCategory extends TenantOwnedEntity {

    @Column(name = "category_name", nullable = false)
    private String name;

    @Column(name = "account_id")
    private UUID accountId;

    protected LedgerCategory() {
    }

    protected LedgerCategory(String name, UUID accountId) {
        this.name = name.trim();
        this.accountId = accountId;
    }

    public void update(String name, UUID accountId) {
        this.name = name.trim();
        this.accountId = accountId;
    }
}
