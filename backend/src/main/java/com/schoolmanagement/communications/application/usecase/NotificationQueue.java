package com.schoolmanagement.communications.application.usecase;

import com.schoolmanagement.communications.CommunicationsApi;
import com.schoolmanagement.communications.application.CommunicationsProperties;
import com.schoolmanagement.communications.domain.model.Notification;
import com.schoolmanagement.communications.domain.model.NotificationTemplate;
import com.schoolmanagement.communications.domain.repository.NotificationRepository;
import com.schoolmanagement.communications.domain.repository.NotificationTemplateRepository;
import com.schoolmanagement.communications.domain.service.TemplateRenderer;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Renders a template and stores the message with its recipients as QUEUED. Template choice: the school's own
 * template in the school language, else the system default in that language, else any language (English first).
 */
@Service
class NotificationQueue implements CommunicationsApi {

    private static final Logger log = LoggerFactory.getLogger(NotificationQueue.class);

    private final NotificationRepository notifications;
    private final NotificationTemplateRepository templates;
    private final CommunicationsProperties properties;
    private final Clock clock;

    NotificationQueue(NotificationRepository notifications, NotificationTemplateRepository templates,
                      CommunicationsProperties properties, Clock clock) {
        this.notifications = notifications;
        this.templates = templates;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public boolean queue(Message message) {
        String channel = message.channel() == null ? "SMS" : message.channel();
        if (message.sourceId() != null && notifications.existsByTypeAndSourceId(message.type(), message.sourceId())) {
            return false;
        }
        List<Recipient> recipients = message.recipients().stream()
                .filter(r -> r.userId() != null || (r.phone() != null && !r.phone().isBlank())).toList();
        if (recipients.isEmpty()) {
            log.info("No recipient for {} {}; nothing queued", message.type(), message.sourceId());
            return false;
        }
        UUID schoolId = TenantContext.requireSchoolId();
        Optional<NotificationTemplate> template = choose(schoolId, message.type(), channel);
        if (template.isEmpty()) {
            log.warn("No template {} for channel {}; nothing queued", message.type(), channel);
            return false;
        }
        String text = TemplateRenderer.render(template.get().getBody(), message.values());
        Notification notification = new Notification(message.type(), message.sourceId(), channel,
                template.get().getLanguageCode(), template.get().getSubject(), text);
        OffsetDateTime now = OffsetDateTime.now(clock);
        recipients.forEach(r -> notification.addRecipient(r.userId(), r.phone(), r.name(), now));
        notifications.save(notification);
        return true;
    }

    private Optional<NotificationTemplate> choose(UUID schoolId, String name, String channel) {
        String language = properties.defaultLanguage();
        List<NotificationTemplate> candidates = templates.findCandidates(schoolId, name, channel);
        return candidates.stream().min(Comparator
                .comparingInt((NotificationTemplate t) -> t.getLanguageCode().equals(language) ? 0 : t.getLanguageCode().equals("en") ? 1 : 2)
                .thenComparingInt(t -> t.isSystemDefault() ? 1 : 0));
    }
}
