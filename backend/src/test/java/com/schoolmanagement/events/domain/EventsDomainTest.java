package com.schoolmanagement.events.domain;

import com.schoolmanagement.events.domain.model.Announcement;
import com.schoolmanagement.events.domain.model.Audience;
import com.schoolmanagement.events.domain.model.AudienceType;
import com.schoolmanagement.events.domain.model.ParticipantStatus;
import com.schoolmanagement.events.domain.model.SchoolEvent;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventsDomainTest {

    private final OffsetDateTime now = OffsetDateTime.parse("2027-03-01T08:00:00+03:00");

    @Test
    void audiencesNeedTheirClassOrGradeAndMatchViewers() {
        assertThatThrownBy(() -> new Audience(AudienceType.CLASS, null, null)).isInstanceOf(BusinessRuleViolationException.class);
        UUID classId = UUID.randomUUID();
        UUID grade = UUID.randomUUID();
        Audience cls = new Audience(AudienceType.CLASS, classId, grade);
        assertThat(cls.gradeLevelId()).isNull();
        assertThat(cls.includes(false, true, Set.of(classId), Set.of())).isTrue();
        assertThat(cls.includes(true, false, Set.of(), Set.of())).isFalse();
        assertThat(new Audience(AudienceType.STAFF, null, null).includes(false, true, Set.of(), Set.of())).isFalse();
        assertThat(new Audience(AudienceType.PARENTS, null, null).includes(false, true, Set.of(), Set.of())).isTrue();
        assertThat(new Audience(AudienceType.GRADE_LEVEL, null, grade).includes(false, true, Set.of(), Set.of(grade))).isTrue();
        assertThat(new Audience(AudienceType.ALL, null, null).includes(false, false, Set.of(), Set.of())).isTrue();
    }

    @Test
    void eventsValidateDatesTypesAndAudiences() {
        SchoolEvent event = new SchoolEvent(UUID.randomUUID(), now);
        List<Audience> all = List.of(new Audience(AudienceType.ALL, null, null));
        assertThatThrownBy(() -> event.describe("Sports", null, "SPORTS", now, now.minusHours(1), false, null, false, all))
                .hasMessageContaining("ends before");
        assertThatThrownBy(() -> event.describe("Sports", null, "PARTY", now, null, false, null, false, all)).hasMessageContaining("type");
        assertThatThrownBy(() -> event.describe("Sports", null, "SPORTS", now, null, false, null, false, List.of()))
                .hasMessageContaining("audience");
        event.describe(" Sports day ", "", "sports", now, now.plusHours(6), false, " Field ", true, all);
        assertThat(event.getTitle()).isEqualTo("Sports day");
        assertThat(event.getType()).isEqualTo("SPORTS");
        assertThat(event.getDescription()).isNull();

        UUID user = UUID.randomUUID();
        event.invite(user);
        event.invite(user);
        assertThat(event.getParticipants()).hasSize(1);
        event.respond(user, ParticipantStatus.CONFIRMED);
        assertThat(event.participant(user).orElseThrow().getStatus()).isEqualTo(ParticipantStatus.CONFIRMED);
        assertThatThrownBy(() -> event.respond(UUID.randomUUID(), ParticipantStatus.CONFIRMED)).isInstanceOf(BusinessRuleViolationException.class);

        event.cancel();
        assertThatThrownBy(event::cancel).isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> event.describe("x", null, "SPORTS", now, null, false, null, false, all))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void announcementsArePublishedOnceAndExpire() {
        Announcement a = new Announcement(UUID.randomUUID(), now);
        a.describe("Closing", "School closes on Friday", now.plusDays(5), true, List.of(new Audience(AudienceType.PARENTS, null, null)));
        assertThat(a.activeAt(now)).isFalse();
        assertThatThrownBy(() -> a.withdraw(now)).isInstanceOf(BusinessRuleViolationException.class);
        a.publish(now);
        assertThat(a.activeAt(now.plusDays(1))).isTrue();
        assertThat(a.activeAt(now.plusDays(6))).isFalse();
        assertThatThrownBy(() -> a.publish(now)).isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> a.describe("x", "y", null, false, List.of(new Audience(AudienceType.ALL, null, null))))
                .isInstanceOf(BusinessRuleViolationException.class);
        a.withdraw(now.plusHours(1));
        assertThat(a.activeAt(now.plusHours(2))).isFalse();

        Announcement expired = new Announcement(UUID.randomUUID(), now);
        expired.describe("Old", "Old news", now.minusDays(1), false, List.of(new Audience(AudienceType.ALL, null, null)));
        assertThatThrownBy(() -> expired.publish(now)).hasMessageContaining("expiry");
    }
}
