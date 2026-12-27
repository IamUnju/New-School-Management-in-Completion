package com.schoolmanagement.communications.infrastructure.job;

import com.schoolmanagement.communications.application.usecase.AutomaticMessages;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import java.util.function.Function;

/**
 * Daily reminder jobs for every active school: fee reminders in the morning; event and examination-schedule reminders
 * (for tomorrow) in the afternoon. Idempotent, so a re-run on the same day sends nothing twice.
 */
@Component
class ReminderJobs {

    private static final Logger log = LoggerFactory.getLogger(ReminderJobs.class);

    private final CoreApi core;
    private final AutomaticMessages messages;
    private final Clock clock;

    ReminderJobs(CoreApi core, AutomaticMessages messages, Clock clock) {
        this.core = core;
        this.messages = messages;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.communications.fee-reminder-cron:0 0 8 * * *}", zone = "Africa/Dar_es_Salaam")
    @SchedulerLock(name = "communications.feeReminders", lockAtMostFor = "PT30M")
    public void feeReminders() {
        forEachSchool("fee reminders", messages::feeReminders);
    }

    @Scheduled(cron = "${app.communications.day-before-reminder-cron:0 0 16 * * *}", zone = "Africa/Dar_es_Salaam")
    @SchedulerLock(name = "communications.dayBeforeReminders", lockAtMostFor = "PT30M")
    public void dayBeforeReminders() {
        forEachSchool("event reminders", messages::eventReminders);
        forEachSchool("exam schedule reminders", messages::examScheduleReminders);
    }

    private void forEachSchool(String what, Function<LocalDate, Integer> job) {
        LocalDate today = LocalDate.now(clock.withZone(java.time.ZoneId.of("Africa/Dar_es_Salaam")));
        for (UUID schoolId : core.activeSchoolIds()) {
            try {
                int queued = TenantContext.callAsSchool(schoolId, () -> job.apply(today));
                if (queued > 0) {
                    log.info("School {}: {} {} queued", schoolId, queued, what);
                }
            } catch (RuntimeException e) {
                log.error("{} failed for school {}", what, schoolId, e);
            }
        }
    }
}
