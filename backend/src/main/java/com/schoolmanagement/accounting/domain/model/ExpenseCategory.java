package com.schoolmanagement.accounting.domain.model;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(schema = "accounting", name = "expense_categories")
@AttributeOverride(name = "id", column = @Column(name = "category_id"))
public class ExpenseCategory extends LedgerCategory {

    protected ExpenseCategory() {
    }

    public ExpenseCategory(String name, UUID accountId) {
        super(name, accountId);
    }
}
