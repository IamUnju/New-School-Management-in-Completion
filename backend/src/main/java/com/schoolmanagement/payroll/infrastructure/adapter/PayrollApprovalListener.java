package com.schoolmanagement.payroll.infrastructure.adapter;

import com.schoolmanagement.audit.ApprovalApi;
import com.schoolmanagement.audit.events.ApprovalDecidedEvent;
import com.schoolmanagement.payroll.application.usecase.PayrollRunUseCase;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Approves a payroll run when its workflow is fully approved (a rejection leaves it calculated for correction). */
@Component
class PayrollApprovalListener {

    private final PayrollRunUseCase runs;

    PayrollApprovalListener(PayrollRunUseCase runs) {
        this.runs = runs;
    }

    @EventListener
    void on(ApprovalDecidedEvent event) {
        if (event.is(ApprovalApi.PAYROLL_APPROVAL) && PayrollRunUseCase.ENTITY.equals(event.entityType()) && event.approved()) {
            runs.completeApproval(event.entityId(), event.decidedBy());
        }
    }
}
