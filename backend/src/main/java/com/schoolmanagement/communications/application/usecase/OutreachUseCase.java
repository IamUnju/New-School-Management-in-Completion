package com.schoolmanagement.communications.application.usecase;

import com.schoolmanagement.communications.CommunicationsApi;
import com.schoolmanagement.communications.application.port.CommunicationPreferences;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.UuidV7;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Bulk SMS to an audience, and each user's communication preferences. */
@Service
public class OutreachUseCase {

    /** Notification types a user can turn off (the rest are always sent). */
    public static final List<String> OPTIONAL_TYPES = List.of("INVOICE_ISSUED", "FEE_REMINDER", "FEE_OVERDUE", "PAYMENT_RECEIVED",
            "EXAM_NUMBER_ISSUED", "RESULTS_PUBLISHED", "STUDENT_ABSENT", "EVENT_ANNOUNCED", "EVENT_REMINDER", "ANNOUNCEMENT",
            "EXAM_SCHEDULE", "PAYROLL_PAID", "BULK");

    public static final int MAX_MESSAGE = 459; // three SMS parts

    public record AudienceDto(@NotBlank String type, UUID classId, UUID gradeLevelId) {
    }

    public record BulkRequest(@NotEmpty @Size(max = 20) List<@Valid AudienceDto> audiences,
                              @NotBlank @Size(max = MAX_MESSAGE) String message) {
    }

    public record AudiencePreview(int recipients, List<String> sample) {
    }

    public record BulkResult(UUID messageId, int recipients) {
    }

    public record Preference(@NotBlank String type, @NotNull Boolean enabled) {
    }

    public record PreferenceUpdate(@NotNull @Size(max = 50) List<@Valid Preference> preferences) {
    }

    private final AudienceRecipients audiences;
    private final CommunicationsApi communications;
    private final CommunicationPreferences preferences;
    private final CoreApi core;

    public OutreachUseCase(AudienceRecipients audiences, CommunicationsApi communications, CommunicationPreferences preferences,
                           CoreApi core) {
        this.audiences = audiences;
        this.communications = communications;
        this.preferences = preferences;
        this.core = core;
    }

    @Transactional(readOnly = true)
    public AudiencePreview preview(List<AudienceDto> list) {
        List<CommunicationsApi.Recipient> recipients = audiences.resolve(specs(list));
        return new AudiencePreview(recipients.size(), recipients.stream().limit(5).map(CommunicationsApi.Recipient::name).toList());
    }

    @Transactional
    public BulkResult send(BulkRequest request) {
        List<CommunicationsApi.Recipient> recipients = audiences.resolve(specs(request.audiences()));
        if (recipients.isEmpty()) {
            throw new BusinessRuleViolationException("NO_RECIPIENTS", "Nobody in this audience has a phone number.");
        }
        Map<String, String> values = new HashMap<>();
        core.findSchool(TenantContext.requireSchoolId()).ifPresent(s -> values.put("school_name", s.name()));
        values.put("message", request.message().trim());
        UUID id = UuidV7.generate();
        communications.queue(new CommunicationsApi.Message("BULK", id, "SMS", values, recipients));
        return new BulkResult(id, recipients.size());
    }

    @Transactional(readOnly = true)
    public List<Preference> myPreferences() {
        Map<String, Boolean> saved = preferences.choices(CurrentUser.userId(), "SMS");
        return OPTIONAL_TYPES.stream().map(t -> new Preference(t, saved.getOrDefault(t, true))).toList();
    }

    @Transactional
    public List<Preference> updateMyPreferences(PreferenceUpdate update) {
        UUID user = CurrentUser.userId();
        for (Preference p : update.preferences()) {
            if (!OPTIONAL_TYPES.contains(p.type())) {
                throw new BusinessRuleViolationException("PREFERENCE_TYPE", "Unknown notification type " + p.type() + ".");
            }
            preferences.set(user, "SMS", p.type(), p.enabled());
        }
        return myPreferences();
    }

    private static List<AudienceRecipients.Spec> specs(List<AudienceDto> list) {
        return list.stream().map(a -> {
            String type = a.type().trim().toUpperCase();
            if (!List.of("ALL", "PARENTS", "STAFF", "STUDENTS", "CLASS", "GRADE_LEVEL").contains(type)) {
                throw new BusinessRuleViolationException("AUDIENCE", "Unknown audience " + a.type() + ".");
            }
            if ("CLASS".equals(type) && a.classId() == null || "GRADE_LEVEL".equals(type) && a.gradeLevelId() == null) {
                throw new BusinessRuleViolationException("AUDIENCE", "Choose the class or grade level.");
            }
            return new AudienceRecipients.Spec(type, a.classId(), a.gradeLevelId());
        }).toList();
    }
}
