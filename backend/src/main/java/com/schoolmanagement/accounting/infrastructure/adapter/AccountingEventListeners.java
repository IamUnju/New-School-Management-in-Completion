package com.schoolmanagement.accounting.infrastructure.adapter;

import com.schoolmanagement.accounting.application.usecase.AutomaticPostingsUseCase;
import com.schoolmanagement.accounting.domain.service.ChartOfAccountsSetup;
import com.schoolmanagement.core.events.SchoolRegisteredEvent;
import com.schoolmanagement.finance.events.PaymentConfirmedEvent;
import com.schoolmanagement.finance.events.PaymentReversedEvent;
import com.schoolmanagement.payroll.events.PayrollPaidEvent;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Posts journals after the source transactions commit (Spring Modulith event registry: a failed posting is retried).
 * A new school gets the default chart of accounts.
 */
@Component
class AccountingEventListeners {

    private final AutomaticPostingsUseCase postings;
    private final ChartOfAccountsSetup chart;

    AccountingEventListeners(AutomaticPostingsUseCase postings, ChartOfAccountsSetup chart) {
        this.postings = postings;
        this.chart = chart;
    }

    @ApplicationModuleListener
    void on(SchoolRegisteredEvent event) {
        TenantContext.runAsSchool(event.schoolId(), chart::ensureDefaults);
    }

    @ApplicationModuleListener
    void on(PaymentConfirmedEvent event) {
        TenantContext.runAsSchool(event.schoolId(), () -> postings.feePaymentConfirmed(event.paymentId()));
    }

    @ApplicationModuleListener
    void on(PaymentReversedEvent event) {
        TenantContext.runAsSchool(event.schoolId(), () -> postings.feePaymentReversed(event.paymentId(), event.reason()));
    }

    @ApplicationModuleListener
    void on(PayrollPaidEvent event) {
        TenantContext.runAsSchool(event.schoolId(), () -> postings.payrollPaid(event.runId()));
    }
}
