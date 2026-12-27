package com.schoolmanagement.examinations.infrastructure.adapter;

import com.schoolmanagement.audit.ApprovalApi;
import com.schoolmanagement.audit.events.ApprovalDecidedEvent;
import com.schoolmanagement.examinations.application.usecase.ResultsUseCase;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Publishes results when the RESULT_PUBLICATION workflow is fully approved (same transaction as the decision). */
@Component
class ExaminationApprovalListener {

    private final ResultsUseCase results;

    ExaminationApprovalListener(ResultsUseCase results) {
        this.results = results;
    }

    @EventListener
    void on(ApprovalDecidedEvent event) {
        if (event.is(ApprovalApi.RESULT_PUBLICATION) && ResultsUseCase.ENTITY.equals(event.entityType()) && event.approved()) {
            results.completePublication(event.entityId(), event.decidedBy());
        }
    }
}
