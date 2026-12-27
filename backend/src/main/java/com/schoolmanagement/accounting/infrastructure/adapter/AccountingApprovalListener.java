package com.schoolmanagement.accounting.infrastructure.adapter;

import com.schoolmanagement.accounting.application.usecase.ExpensesUseCase;
import com.schoolmanagement.audit.ApprovalApi;
import com.schoolmanagement.audit.events.ApprovalDecidedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Completes an expense request when its approval workflow is decided (same transaction as the decision). */
@Component
class AccountingApprovalListener {

    private final ExpensesUseCase expenses;

    AccountingApprovalListener(ExpensesUseCase expenses) {
        this.expenses = expenses;
    }

    @EventListener
    void on(ApprovalDecidedEvent event) {
        if (event.is(ApprovalApi.EXPENSE_APPROVAL) && ExpensesUseCase.ENTITY.equals(event.entityType())) {
            expenses.completeDecision(event.entityId(), event.approved(), event.decidedBy(), event.comment());
        }
    }
}
