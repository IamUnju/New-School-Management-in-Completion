package com.schoolmanagement.finance.infrastructure.job;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.finance.application.FinanceProperties;
import com.schoolmanagement.finance.application.dto.request.GenerateInvoicesRequest;
import com.schoolmanagement.finance.application.usecase.GenerateInvoicesUseCase;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Every morning, for each active school: once the active term has started, invoice every active enrollment.
 * Safe to run any number of times (students already invoiced for the term are skipped).
 */
@Component
class TermInvoicingJob {

    private static final Logger log = LoggerFactory.getLogger(TermInvoicingJob.class);

    private final CoreApi core;
    private final GenerateInvoicesUseCase invoices;
    private final FinanceProperties properties;
    private final Clock clock;

    TermInvoicingJob(CoreApi core, GenerateInvoicesUseCase invoices, FinanceProperties properties, Clock clock) {
        this.core = core;
        this.invoices = invoices;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.finance.invoicing-cron:0 15 6 * * *}", zone = "Africa/Dar_es_Salaam")
    @SchedulerLock(name = "finance.termInvoicing", lockAtMostFor = "PT30M")
    public void run() {
        if (!properties.autoInvoicing()) {
            return;
        }
        LocalDate today = LocalDate.now(clock);
        for (UUID schoolId : core.activeSchoolIds()) {
            try {
                TenantContext.runAsSchool(schoolId, () -> core.activeTerm()
                        .filter(term -> !term.startDate().isAfter(today))
                        .ifPresent(term -> {
                            var result = invoices.generate(new GenerateInvoicesRequest(term.id(), null, null));
                            if (result.created() > 0) {
                                log.info("School {}: {} invoices issued for {}", schoolId, result.created(), term.name());
                            }
                        }));
            } catch (RuntimeException e) {
                log.error("Term invoicing failed for school {}", schoolId, e);
            }
        }
    }
}
