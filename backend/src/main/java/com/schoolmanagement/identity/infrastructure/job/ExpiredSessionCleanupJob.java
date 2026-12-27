package com.schoolmanagement.identity.infrastructure.job;

import com.schoolmanagement.identity.domain.repository.UserSessionRepository;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;

/** Nightly removal of sessions that expired more than 30 days ago. */
@Component
class ExpiredSessionCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(ExpiredSessionCleanupJob.class);

    private final UserSessionRepository sessions;
    private final Clock clock;

    ExpiredSessionCleanupJob(UserSessionRepository sessions, Clock clock) {
        this.sessions = sessions;
        this.clock = clock;
    }

    @Scheduled(cron = "0 30 2 * * *", zone = "Africa/Dar_es_Salaam")
    @SchedulerLock(name = "identity.expiredSessionCleanup", lockAtMostFor = "PT10M")
    @Transactional
    public void cleanUp() {
        int removed = sessions.deleteExpiredBefore(OffsetDateTime.now(clock).minusDays(30));
        if (removed > 0) {
            log.info("Removed {} expired sessions", removed);
        }
    }
}
