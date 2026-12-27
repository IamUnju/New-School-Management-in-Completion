package com.schoolmanagement.communications.infrastructure.adapter;

import com.schoolmanagement.communications.application.usecase.AutomaticMessages;
import com.schoolmanagement.events.events.AnnouncementPublishedEvent;
import com.schoolmanagement.events.events.EventCreatedEvent;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.events.StudentAbsentEvent;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** SMS for a student marked absent, a new event that notifies parents, and an announcement published with SMS. */
@Component
class MoreNotificationListeners {

    private final AutomaticMessages messages;

    MoreNotificationListeners(AutomaticMessages messages) {
        this.messages = messages;
    }

    @ApplicationModuleListener
    void on(StudentAbsentEvent event) {
        TenantContext.runAsSchool(event.schoolId(), () -> messages.studentAbsent(event.studentId(), event.date()));
    }

    @ApplicationModuleListener
    void on(EventCreatedEvent event) {
        if (event.notifyParents()) {
            TenantContext.runAsSchool(event.schoolId(), () -> messages.eventAnnounced(event.eventId()));
        }
    }

    @ApplicationModuleListener
    void on(AnnouncementPublishedEvent event) {
        if (event.sendSms()) {
            TenantContext.runAsSchool(event.schoolId(), () -> messages.announcementPublished(event.announcementId()));
        }
    }
}
