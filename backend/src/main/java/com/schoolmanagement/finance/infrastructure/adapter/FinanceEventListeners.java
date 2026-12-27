package com.schoolmanagement.finance.infrastructure.adapter;

import com.schoolmanagement.core.events.SchoolRegisteredEvent;
import com.schoolmanagement.finance.application.usecase.FeeAccounts;
import com.schoolmanagement.finance.application.usecase.SetupFinanceDefaultsUseCase;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.events.StudentAdmittedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * New schools get the default fee categories; newly admitted students get a fee account with a control number
 * (so it can be printed on the admission letter). Both are idempotent and retried by the event registry.
 */
@Component
class FinanceEventListeners {

    private static final Logger log = LoggerFactory.getLogger(FinanceEventListeners.class);

    private final SetupFinanceDefaultsUseCase defaults;
    private final FeeAccounts accounts;

    FinanceEventListeners(SetupFinanceDefaultsUseCase defaults, FeeAccounts accounts) {
        this.defaults = defaults;
        this.accounts = accounts;
    }

    @ApplicationModuleListener
    void on(SchoolRegisteredEvent event) {
        int created = TenantContext.callAsSchool(event.schoolId(), defaults::apply);
        log.info("Fee categories for school {}: {} created", event.schoolCode(), created);
    }

    @ApplicationModuleListener
    void on(StudentAdmittedEvent event) {
        TenantContext.runAsSchool(event.schoolId(), () -> accounts.ensure(event.studentId()));
    }
}
