package com.schoolmanagement.hr.infrastructure.adapter;

import com.schoolmanagement.core.events.SchoolRegisteredEvent;
import com.schoolmanagement.hr.application.usecase.LeaveUseCase;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** A new school gets the default leave types (idempotent; retried by the event registry on failure). */
@Component
class HrDefaultsListener {

    private final LeaveUseCase leave;

    HrDefaultsListener(LeaveUseCase leave) {
        this.leave = leave;
    }

    @ApplicationModuleListener
    void on(SchoolRegisteredEvent event) {
        TenantContext.runAsSchool(event.schoolId(), leave::createDefaults);
    }
}
