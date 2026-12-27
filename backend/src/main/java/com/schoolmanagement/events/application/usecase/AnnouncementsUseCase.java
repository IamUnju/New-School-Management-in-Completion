package com.schoolmanagement.events.application.usecase;

import com.schoolmanagement.events.application.dto.EventDtos;
import com.schoolmanagement.events.domain.model.Announcement;
import com.schoolmanagement.events.domain.repository.AnnouncementRepository;
import com.schoolmanagement.events.events.AnnouncementPublishedEvent;
import com.schoolmanagement.identity.IdentityApi;
import com.schoolmanagement.identity.UserAccountSummary;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.shared.web.PageResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Announcements: drafted, published (optionally sent by SMS), withdrawn or left to expire. */
@Service
public class AnnouncementsUseCase {

    private final AnnouncementRepository announcements;
    private final AudienceLabels audiences;
    private final IdentityApi identity;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    public AnnouncementsUseCase(AnnouncementRepository announcements, AudienceLabels audiences, IdentityApi identity,
                                ApplicationEventPublisher publisher, Clock clock) {
        this.announcements = announcements;
        this.audiences = audiences;
        this.identity = identity;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<EventDtos.Announcement> list(Pageable pageable) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return PageResponse.from(announcements.findPage(pageable), a -> toDto(a, now));
    }

    @Transactional(readOnly = true)
    public List<EventDtos.Announcement> active() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return announcements.findActive(now).stream().map(a -> toDto(a, now)).toList();
    }

    @Transactional
    public EventDtos.Announcement create(EventDtos.AnnouncementRequest r, boolean publishNow) {
        Announcement announcement = new Announcement(CurrentUser.userId(), OffsetDateTime.now(clock));
        announcement.describe(r.title(), r.content(), r.expiresAt(), Boolean.TRUE.equals(r.sendSms()), audiences.toAudiences(r.audiences()));
        announcements.saveAndFlush(announcement);
        if (publishNow) {
            publish(announcement);
        }
        return toDto(announcement, OffsetDateTime.now(clock));
    }

    @Transactional
    public EventDtos.Announcement update(UUID id, EventDtos.AnnouncementRequest r) {
        Announcement announcement = require(id);
        announcement.describe(r.title(), r.content(), r.expiresAt(), Boolean.TRUE.equals(r.sendSms()), audiences.toAudiences(r.audiences()));
        return toDto(announcement, OffsetDateTime.now(clock));
    }

    @Transactional
    public EventDtos.Announcement publish(UUID id) {
        Announcement announcement = require(id);
        publish(announcement);
        return toDto(announcement, OffsetDateTime.now(clock));
    }

    private void publish(Announcement announcement) {
        announcement.publish(OffsetDateTime.now(clock));
        publisher.publishEvent(new AnnouncementPublishedEvent(TenantContext.requireSchoolId(), announcement.getId(),
                announcement.isSendSms(), clock.instant()));
    }

    @Transactional
    public EventDtos.Announcement withdraw(UUID id) {
        Announcement announcement = require(id);
        announcement.withdraw(OffsetDateTime.now(clock));
        return toDto(announcement, OffsetDateTime.now(clock));
    }

    @Transactional
    public void delete(UUID id) {
        Announcement announcement = require(id);
        if (announcement.published()) {
            throw new com.schoolmanagement.shared.domain.BusinessRuleViolationException("ANNOUNCEMENT_PUBLISHED",
                    "A published announcement cannot be deleted; withdraw it instead.");
        }
        announcements.delete(announcement);
    }

    private Announcement require(UUID id) {
        return announcements.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Announcement", id));
    }

    private EventDtos.Announcement toDto(Announcement a, OffsetDateTime now) {
        String state = !a.published() ? "DRAFT" : a.activeAt(now) ? "ACTIVE" : "EXPIRED";
        String createdBy = a.getCreatedBy() == null ? null
                : identity.findUser(a.getCreatedBy()).map(UserAccountSummary::displayName).orElse(null);
        return new EventDtos.Announcement(a.getId(), a.getTitle(), a.getContent(), a.getPublishedAt(), a.getExpiresAt(), a.isSendSms(),
                state, audiences.toDtos(a.audienceList()), createdBy, a.getCreatedAt());
    }
}
