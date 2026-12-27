package com.schoolmanagement.communications.domain;

import com.schoolmanagement.communications.domain.model.DeliveryStatus;
import com.schoolmanagement.communications.domain.model.Notification;
import com.schoolmanagement.communications.domain.model.NotificationRecipient;
import com.schoolmanagement.communications.domain.service.TemplateRenderer;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxRulesTest {

    @Test
    void placeholdersAreFilledAndUnknownOnesRemoved() {
        String text = TemplateRenderer.render("{{school_name}}: {{ student_name }} paid {{currency}} {{amount}}. {{nope}}",
                Map.of("school_name", "Kibo", "student_name", "Neema", "currency", "TZS", "amount", "50,000"));
        assertThat(text).isEqualTo("Kibo: Neema paid TZS 50,000.");
    }

    @Test
    void valuesWithDollarSignsAreInsertedLiterally() {
        assertThat(TemplateRenderer.render("Ref {{r}}", Map.of("r", "$1\\x"))).isEqualTo("Ref $1\\x");
    }

    @Test
    void failedAttemptsBackOffExponentiallyThenFail() {
        OffsetDateTime t0 = OffsetDateTime.parse("2027-01-10T08:00:00+03:00");
        NotificationRecipient r = new Notification("X", null, "SMS", "sw", null, "hello")
                .addRecipient(null, "+255754000111", "Asha", t0);
        r.markAttemptFailed("timeout", t0, 3);
        assertThat(r.getStatus()).isEqualTo(DeliveryStatus.QUEUED);
        assertThat(r.getNextAttemptAt()).isEqualTo(t0.plusMinutes(1));
        r.markAttemptFailed("timeout", t0, 3);
        assertThat(r.getNextAttemptAt()).isEqualTo(t0.plusMinutes(2));
        r.markAttemptFailed("timeout", t0, 3);
        assertThat(r.getStatus()).isEqualTo(DeliveryStatus.FAILED);
        r.requeue(t0);
        assertThat(r.getStatus()).isEqualTo(DeliveryStatus.QUEUED);
        assertThat(r.getAttempts()).isZero();
        r.markSent(t0);
        assertThat(r.getStatus()).isEqualTo(DeliveryStatus.SENT);
    }
}
