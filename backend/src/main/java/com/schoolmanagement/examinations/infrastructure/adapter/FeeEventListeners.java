package com.schoolmanagement.examinations.infrastructure.adapter;

import com.schoolmanagement.examinations.application.usecase.ExaminationEligibilityService;
import com.schoolmanagement.finance.events.PaymentConfirmedEvent;
import com.schoolmanagement.finance.events.PaymentReversedEvent;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Fee events drive examination numbers: a confirmed payment may clear the student (number issued), a reversal may
 * un-clear them (number flagged for review, never deleted). Runs after the finance transaction commits; the
 * event registry retries failures, and both handlers are idempotent.
 */
@Component
class FeeEventListeners {

    private static final Logger log = LoggerFactory.getLogger(FeeEventListeners.class);

    private final ExaminationEligibilityService eligibility;

    FeeEventListeners(ExaminationEligibilityService eligibility) {
        this.eligibility = eligibility;
    }

    @ApplicationModuleListener
    void on(PaymentConfirmedEvent event) {
        var result = TenantContext.callAsSchool(event.schoolId(), () -> eligibility.evaluateStudent(event.studentId()));
        if (result.issued() > 0) {
            log.info("Payment {} cleared student {}: {} examination number(s) issued", event.paymentId(), event.studentId(),
                    result.issued());
        }
    }

    @ApplicationModuleListener
    void on(PaymentReversedEvent event) {
        int flagged = TenantContext.callAsSchool(event.schoolId(), () -> eligibility.reviewAfterReversal(event.studentId()));
        if (flagged > 0) {
            log.info("Payment {} reversed: {} examination number(s) of student {} flagged for review", event.paymentId(),
                    flagged, event.studentId());
        }
    }
}
