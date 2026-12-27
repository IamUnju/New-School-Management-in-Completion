package com.schoolmanagement.communications.application.usecase;

import com.schoolmanagement.communications.application.dto.request.TemplateRequest;
import com.schoolmanagement.communications.application.dto.response.NotificationResponse;
import com.schoolmanagement.communications.application.dto.response.TemplateResponse;
import com.schoolmanagement.communications.domain.model.DeliveryStatus;
import com.schoolmanagement.communications.domain.model.Notification;
import com.schoolmanagement.communications.domain.model.NotificationTemplate;
import com.schoolmanagement.communications.domain.repository.NotificationRecipientRepository;
import com.schoolmanagement.communications.domain.repository.NotificationRepository;
import com.schoolmanagement.communications.domain.repository.NotificationTemplateRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The outbox (sent and queued messages), manual retry, and the school's message templates. */
@Service
public class MessagesUseCase {

    private static final Set<String> SORTABLE = Set.of("createdAt", "type");

    private final NotificationRepository notifications;
    private final NotificationRecipientRepository recipients;
    private final NotificationTemplateRepository templates;
    private final Clock clock;

    public MessagesUseCase(NotificationRepository notifications, NotificationRecipientRepository recipients,
                           NotificationTemplateRepository templates, Clock clock) {
        this.notifications = notifications;
        this.recipients = recipients;
        this.templates = templates;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> search(String type, DeliveryStatus status, String query, Pageable pageable) {
        String like = query == null || query.isBlank() ? "" : "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
        return PageResponse.from(notifications.search(type == null || type.isBlank() ? null : type, status, like,
                PageRequests.of(pageable, SORTABLE, Sort.by(Sort.Direction.DESC, "createdAt"))), MessagesUseCase::toResponse);
    }

    /** Puts a FAILED recipient back in the queue. */
    @Transactional
    public NotificationResponse retry(UUID recipientId) {
        var recipient = recipients.findInSchool(recipientId, TenantContext.requireSchoolId())
                .orElseThrow(() -> new ResourceNotFoundException("Recipient", recipientId));
        if (recipient.getStatus() != DeliveryStatus.FAILED) {
            throw new BusinessRuleViolationException("NOT_FAILED", "Only a failed message can be sent again.");
        }
        recipient.requeue(OffsetDateTime.now(clock));
        return toResponse(recipient.getNotification());
    }

    /** One row per template name, channel and language: the school's version if it has one, else the default. */
    @Transactional(readOnly = true)
    public List<TemplateResponse> templates() {
        Map<String, TemplateResponse> effective = new LinkedHashMap<>();
        for (NotificationTemplate t : templates.findVisible(TenantContext.requireSchoolId())) {
            effective.putIfAbsent(t.getName() + "|" + t.getChannel() + "|" + t.getLanguageCode(), toResponse(t));
        }
        return new ArrayList<>(effective.values());
    }

    @Transactional
    public TemplateResponse saveTemplate(TemplateRequest request) {
        UUID schoolId = TenantContext.requireSchoolId();
        String channel = request.channel() == null ? "SMS" : request.channel();
        String language = request.languageCode() == null ? "sw" : request.languageCode();
        String name = request.name().trim().toUpperCase(Locale.ROOT);
        List<NotificationTemplate> candidates = templates.findCandidates(schoolId, name, channel).stream()
                .filter(t -> t.getLanguageCode().equals(language)).toList();
        if (candidates.isEmpty()) {
            throw new ResourceNotFoundException("No template " + name + " exists for " + channel + "/" + language);
        }
        NotificationTemplate own = candidates.stream().filter(t -> !t.isSystemDefault()).findFirst()
                .orElseGet(() -> templates.save(new NotificationTemplate(schoolId, name, channel, language, request.subject(), request.body())));
        own.change(request.subject(), request.body());
        return toResponse(own);
    }

    /** Removes the school's version so the system default applies again. */
    @Transactional
    public void resetTemplate(UUID templateId) {
        NotificationTemplate t = templates.findById(templateId)
                .filter(x -> TenantContext.requireSchoolId().equals(x.getSchoolId()))
                .orElseThrow(() -> new ResourceNotFoundException("Template", templateId));
        templates.delete(t);
    }

    private static TemplateResponse toResponse(NotificationTemplate t) {
        return new TemplateResponse(t.getId(), t.getName(), t.getChannel(), t.getLanguageCode(), t.getSubject(), t.getBody(),
                !t.isSystemDefault());
    }

    static NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getChannel(), n.getLanguageCode(), n.getTitle(),
                n.getMessage(), n.getCreatedAt(), n.getRecipients().stream().map(r -> new NotificationResponse.Recipient(
                r.getId(), r.getName(), mask(r.getPhone()), r.getStatus().name(), r.getAttempts(), r.getNextAttemptAt(),
                r.getSentAt(), r.getLastError())).toList());
    }

    private static String mask(String phone) {
        return phone == null || phone.length() < 8 ? phone : phone.substring(0, 6) + "***" + phone.substring(phone.length() - 3);
    }
}
