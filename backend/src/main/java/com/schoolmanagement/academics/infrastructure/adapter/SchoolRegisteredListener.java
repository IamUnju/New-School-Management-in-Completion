package com.schoolmanagement.academics.infrastructure.adapter;

import com.schoolmanagement.academics.application.usecase.SetupAcademicDefaultsUseCase;
import com.schoolmanagement.core.events.SchoolRegisteredEvent;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * A new school gets the default subjects, the national curriculum and A-Level combinations. Runs after the
 * onboarding transaction commits; the event registry retries it if it fails, and the setup is idempotent.
 */
@Component
class SchoolRegisteredListener {

    private static final Logger log = LoggerFactory.getLogger(SchoolRegisteredListener.class);

    private final SetupAcademicDefaultsUseCase setup;

    SchoolRegisteredListener(SetupAcademicDefaultsUseCase setup) {
        this.setup = setup;
    }

    @ApplicationModuleListener
    void on(SchoolRegisteredEvent event) {
        var result = TenantContext.callAsSchool(event.schoolId(), setup::apply);
        log.info("Academic defaults for school {}: {}", event.schoolCode(), result);
    }
}
