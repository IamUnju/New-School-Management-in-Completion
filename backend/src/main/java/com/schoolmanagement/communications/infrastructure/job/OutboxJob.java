package com.schoolmanagement.communications.infrastructure.job;

import com.schoolmanagement.communications.application.usecase.OutboxDispatcher;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Sends queued messages of every active school (one instance at a time across servers, via ShedLock). */
@Component
class OutboxJob {

    private static final Logger log = LoggerFactory.getLogger(OutboxJob.class);

    private final CoreApi core;
    private final OutboxDispatcher dispatcher;

    OutboxJob(CoreApi core, OutboxDispatcher dispatcher) {
        this.core = core;
        this.dispatcher = dispatcher;
    }

    @Scheduled(fixedDelayString = "${app.communications.outbox.poll-interval:PT15S}", initialDelayString = "PT20S")
    @SchedulerLock(name = "communications.outbox", lockAtMostFor = "PT5M")
    public void run() {
        for (UUID schoolId : core.activeSchoolIds()) {
            try {
                var result = TenantContext.callAsSchool(schoolId, dispatcher::dispatchDue);
                if (result.sent() + result.failed() > 0) {
                    log.info("School {}: {} SMS sent, {} failed, {} skipped", schoolId, result.sent(), result.failed(), result.skipped());
                }
            } catch (RuntimeException e) {
                log.error("Outbox dispatch failed for school {}", schoolId, e);
            }
        }
    }
}
