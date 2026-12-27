package com.schoolmanagement.communications.application.usecase;

import com.schoolmanagement.communications.application.CommunicationsProperties;
import com.schoolmanagement.communications.application.port.CommunicationPreferences;
import com.schoolmanagement.communications.application.port.SmsProvider;
import com.schoolmanagement.communications.domain.model.NotificationLog;
import com.schoolmanagement.communications.domain.model.NotificationRecipient;
import com.schoolmanagement.communications.domain.repository.NotificationLogRepository;
import com.schoolmanagement.communications.domain.repository.NotificationRecipientRepository;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Sends due QUEUED messages of the current school through the SMS provider. Every attempt is logged in
 * notification_logs; failures are retried with exponential backoff up to the maximum number of attempts.
 * Recipients who turned the notification type off in their preferences are skipped.
 */
@Service
public class OutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);

    private final NotificationRecipientRepository recipients;
    private final NotificationLogRepository logs;
    private final SmsProvider sms;
    private final CommunicationPreferences preferences;
    private final CommunicationsProperties properties;
    private final Clock clock;

    public OutboxDispatcher(NotificationRecipientRepository recipients, NotificationLogRepository logs, SmsProvider sms,
                            CommunicationPreferences preferences, CommunicationsProperties properties, Clock clock) {
        this.recipients = recipients;
        this.logs = logs;
        this.sms = sms;
        this.preferences = preferences;
        this.properties = properties;
        this.clock = clock;
    }

    public record DispatchResult(int sent, int failed, int skipped) {
    }

    @Transactional
    public DispatchResult dispatchDue() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<NotificationRecipient> due = recipients.findDue(TenantContext.requireSchoolId(), now,
                PageRequest.of(0, properties.outbox().batchSize()));
        int sent = 0, failed = 0, skipped = 0;
        for (NotificationRecipient recipient : due) {
            var notification = recipient.getNotification();
            if (recipient.getUserId() != null
                    && !preferences.allows(recipient.getUserId(), notification.getChannel(), notification.getType())) {
                recipient.skip("Turned off by the recipient's preferences");
                logs.save(new NotificationLog(recipient.getId(), notification.getChannel(), null, "SKIPPED", now));
                skipped++;
                continue;
            }
            if (recipient.getPhone() == null) {
                recipient.markAttemptFailed("No phone number", now, 1);
                logs.save(new NotificationLog(recipient.getId(), notification.getChannel(), null, "FAILED", now));
                failed++;
                continue;
            }
            SmsProvider.SmsResult result;
            try {
                result = sms.send(recipient.getPhone(), notification.getMessage());
            } catch (RuntimeException e) {
                result = SmsProvider.SmsResult.failed(e.getMessage());
            }
            if (result.accepted()) {
                recipient.markSent(now);
                logs.save(new NotificationLog(recipient.getId(), notification.getChannel(), result.providerReference(), "SENT", now));
                sent++;
            } else {
                recipient.markAttemptFailed(result.error(), now, properties.outbox().maxAttempts());
                logs.save(new NotificationLog(recipient.getId(), notification.getChannel(), null, "FAILED", now));
                log.warn("SMS to recipient {} failed ({}): {}", recipient.getId(), sms.name(), result.error());
                failed++;
            }
        }
        return new DispatchResult(sent, failed, skipped);
    }
}
