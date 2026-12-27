package com.schoolmanagement.finance.infrastructure.adapter;

import com.schoolmanagement.audit.ApprovalApi;
import com.schoolmanagement.audit.events.ApprovalDecidedEvent;
import com.schoolmanagement.finance.application.usecase.PaymentReversalUseCase;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Completes a payment reversal when its approval workflow is decided (same transaction as the decision). */
@Component
class FinanceApprovalListener {

    private final PaymentReversalUseCase reversals;

    FinanceApprovalListener(PaymentReversalUseCase reversals) {
        this.reversals = reversals;
    }

    @EventListener
    void on(ApprovalDecidedEvent event) {
        if (!event.is(ApprovalApi.PAYMENT_REVERSAL) || !PaymentReversalUseCase.ENTITY.equals(event.entityType())) {
            return;
        }
        if (event.approved()) {
            reversals.completeApproval(event.entityId(), event.decidedBy(), event.comment());
        } else {
            reversals.completeRejection(event.entityId(), event.decidedBy(), event.comment());
        }
    }
}
