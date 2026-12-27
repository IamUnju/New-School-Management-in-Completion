package com.schoolmanagement.examinations.infrastructure.adapter;

import com.schoolmanagement.core.events.SchoolRegisteredEvent;
import com.schoolmanagement.examinations.application.usecase.GradingSetupUseCase;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * A new school gets grading systems per education level and the default assessment types with weights. Runs after
 * the onboarding transaction commits; retried by the event registry on failure; the set-up is idempotent.
 */
@Component
class GradingDefaultsListener {

    private static final Logger log = LoggerFactory.getLogger(GradingDefaultsListener.class);

    private final GradingSetupUseCase setup;

    GradingDefaultsListener(GradingSetupUseCase setup) {
        this.setup = setup;
    }

    @ApplicationModuleListener
    void on(SchoolRegisteredEvent event) {
        var result = TenantContext.callAsSchool(event.schoolId(), setup::applyDefaults);
        log.info("Grading defaults for school {}: {}", event.schoolCode(), result);
    }
}
