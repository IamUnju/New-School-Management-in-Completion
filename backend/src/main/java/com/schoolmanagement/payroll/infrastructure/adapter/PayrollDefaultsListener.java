package com.schoolmanagement.payroll.infrastructure.adapter;

import com.schoolmanagement.core.events.SchoolRegisteredEvent;
import com.schoolmanagement.payroll.application.usecase.PayrollSetupUseCase;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** A new school gets the default salary components, Tanzanian statutory rates and the Standard structure. */
@Component
class PayrollDefaultsListener {

    private final PayrollSetupUseCase setup;

    PayrollDefaultsListener(PayrollSetupUseCase setup) {
        this.setup = setup;
    }

    @ApplicationModuleListener
    void on(SchoolRegisteredEvent event) {
        TenantContext.runAsSchool(event.schoolId(), setup::applyDefaults);
    }
}
