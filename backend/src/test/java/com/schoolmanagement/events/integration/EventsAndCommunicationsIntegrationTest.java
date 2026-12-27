package com.schoolmanagement.events.integration;

import com.schoolmanagement.communications.application.usecase.AutomaticMessages;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.support.FeeFixtures;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.schoolmanagement.support.FeeFixtures.await;
import static com.schoolmanagement.support.FeeFixtures.item;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Events with audiences → SMS to the parents of that class; calendar with holidays; announcements with SMS; bulk SMS;
 * fee reminders (idempotent); absence SMS; communication preferences.
 */
@IntegrationTest
class EventsAndCommunicationsIntegrationTest {

    @Autowired
    TestApi api;

    @Autowired
    AutomaticMessages messages;

    TestApi.OnboardedSchool school;
    String admin;
    FeeFixtures fx;
    String yearId;
    Map<String, String> classes;
    String asha;
    String ashaPhone;
    String juma;
    String jumaPhone;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Events");
        admin = school.adminToken();
        fx = new FeeFixtures(api, admin);
        yearId = fx.currentYear().path("id").asString();
        classes = fx.generateClasses(yearId);
        String[] a = TestApi.randomPhone();
        String[] j = TestApi.randomPhone();
        ashaPhone = mask(a[1]);
        jumaPhone = mask(j[1]);
        asha = fx.admit(classes.get("Form 1A"), "Asha", "Mrema", false, a[0]);
        juma = fx.admit(classes.get("Form 2A"), "Juma", "Kimaro", false, j[0]);
    }

    private List<JsonNode> messagesOfType(String type) {
        List<JsonNode> list = new ArrayList<>();
        for (JsonNode m : api.get("/api/v1/communications/messages?size=100&type=" + type, admin).expect(200).body().path("content")) {
            list.add(m);
        }
        return list;
    }

    /** The messages API masks phone numbers: +25577***600. */
    private static String mask(String e164) {
        return e164.substring(0, 6) + "***" + e164.substring(e164.length() - 3);
    }

    private static List<String> phones(JsonNode message) {
        List<String> phones = new ArrayList<>();
        message.path("recipients").forEach(r -> phones.add(r.path("phone").asString()));
        return phones;
    }

    private Map<String, Object> event(String title, List<Map<String, Object>> audiences, boolean notify) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("type", "MEETING");
        body.put("start", "2027-03-10T09:00:00+03:00");
        body.put("end", "2027-03-10T12:00:00+03:00");
        body.put("location", "School hall");
        body.put("notifyParents", notify);
        body.put("audiences", audiences);
        return body;
    }

    @Test
    void eventsReachTheirAudienceAndAppearOnTheCalendar() {
        JsonNode created = api.post("/api/v1/events", event("Form 1 parents meeting",
                List.of(Map.of("type", "CLASS", "classId", classes.get("Form 1A"))), true), admin).expect(201).data();
        assertThat(created.path("audiences").get(0).path("label").asString()).isEqualTo("Form 1A");
        api.post("/api/v1/events", event("Bad", List.of(Map.of("type", "CLASS")), false), admin).expect(422);

        JsonNode sms = await(() -> messagesOfType("EVENT_ANNOUNCED").isEmpty() ? null : messagesOfType("EVENT_ANNOUNCED").get(0), "event SMS");
        assertThat(phones(sms)).containsExactly(ashaPhone);
        assertThat(sms.path("message").asString()).contains("Form 1 parents meeting").contains("School hall");

        api.post("/api/v1/events/holidays", Map.of("name", "Karume Day", "startDate", "2027-04-07", "endDate", "2027-04-07"), admin).expect(201);
        api.post("/api/v1/events/holidays", Map.of("name", "Bad", "startDate", "2027-04-08", "endDate", "2027-04-07"), admin).expect(422);
        JsonNode calendar = api.get("/api/v1/events/calendar?from=2027-03-01&to=2027-04-30", admin).expect(200).data();
        assertThat(calendar.findValuesAsString("kind")).containsExactly("EVENT", "HOLIDAY");
        api.get("/api/v1/events/calendar?from=2027-03-01&to=2029-04-30", admin).expect(422);

        // a teacher may view but not manage
        String teacher = api.teacherLogin(admin, api.createTeacher(admin, "Rehema", "Said", null), "rehema" + school.code().toLowerCase());
        api.get("/api/v1/events/" + created.path("id").asString(), teacher).expect(200);
        api.post("/api/v1/events/" + created.path("id").asString() + "/cancel", null, teacher).expect(403);
        assertThat(api.post("/api/v1/events/" + created.path("id").asString() + "/cancel", null, admin).expect(200).data()
                .path("status").asString()).isEqualTo("CANCELLED");

        // another school cannot see it
        api.get("/api/v1/events/" + created.path("id").asString(), api.onboardSchool("OtherEvents").adminToken()).expect(404);
    }

    @Test
    void announcementsAndBulkMessagesAreSentToTheAudience() {
        JsonNode draft = api.post("/api/v1/events/announcements", Map.of("title", "Closing day", "content", "School closes on Friday",
                "sendSms", true, "audiences", List.of(Map.of("type", "PARENTS"))), admin).expect(201).data();
        assertThat(draft.path("state").asString()).isEqualTo("DRAFT");
        assertThat(api.get("/api/v1/events/announcements/active", admin).expect(200).data()).isEmpty();
        api.post("/api/v1/events/announcements/" + draft.path("id").asString() + "/publish", null, admin).expect(200);
        api.post("/api/v1/events/announcements/" + draft.path("id").asString() + "/publish", null, admin).expect(422);
        assertThat(api.get("/api/v1/events/announcements/active", admin).expect(200).data()).hasSize(1);
        JsonNode sms = await(() -> messagesOfType("ANNOUNCEMENT").isEmpty() ? null : messagesOfType("ANNOUNCEMENT").get(0), "announcement SMS");
        assertThat(phones(sms)).containsExactlyInAnyOrder(ashaPhone, jumaPhone);
        api.post("/api/v1/events/announcements/" + draft.path("id").asString() + "/withdraw", null, admin).expect(200);
        assertThat(api.get("/api/v1/events/announcements/active", admin).expect(200).data()).isEmpty();
        api.delete("/api/v1/events/announcements/" + draft.path("id").asString(), admin).expect(422);

        // bulk SMS to one grade level
        String form2 = classes.get("grade:Form 2A");
        JsonNode preview = api.post("/api/v1/communications/bulk/preview", List.of(Map.of("type", "GRADE_LEVEL", "gradeLevelId", form2)),
                admin).expect(200).data();
        assertThat(preview.path("recipients").asInt()).isEqualTo(1);
        JsonNode sent = api.post("/api/v1/communications/bulk", Map.of("audiences", List.of(Map.of("type", "GRADE_LEVEL", "gradeLevelId", form2)),
                "message", "Form 2 trip on Monday"), admin).expect(201).data();
        assertThat(sent.path("recipients").asInt()).isEqualTo(1);
        JsonNode bulk = messagesOfType("BULK").get(0);
        assertThat(phones(bulk)).containsExactly(jumaPhone);
        assertThat(bulk.path("message").asString()).contains("Form 2 trip on Monday");
        api.post("/api/v1/communications/bulk", Map.of("audiences", List.of(Map.of("type", "CLASS")), "message", "x"), admin).expect(422);
    }

    @Test
    void feeRemindersAbsenceSmsAndPreferences() {
        Map<String, String> categories = fx.categories();
        List<String> terms = fx.terms();
        fx.activeStructure(yearId, classes.get("grade:Form 1A"), "Form 1 fees", List.of(item(categories.get("TUITION"), terms.get(0), 400_000)));
        api.post("/api/v1/finance/invoices/generate", Map.of("termId", terms.get(0)), admin).expect(200);
        JsonNode invoice = api.get("/api/v1/finance/invoices?studentId=" + asha, admin).expect(200).body().path("content").get(0);
        LocalDate due = LocalDate.parse(invoice.path("dueDate").asString());

        int first = TenantContext.callAsSchool(school.schoolId(), () -> messages.feeReminders(due.minusDays(7)));
        int again = TenantContext.callAsSchool(school.schoolId(), () -> messages.feeReminders(due.minusDays(7)));
        assertThat(first).isEqualTo(1);
        assertThat(again).isZero();
        assertThat(TenantContext.callAsSchool(school.schoolId(), () -> messages.feeReminders(due.minusDays(3)))).isZero();
        assertThat(TenantContext.callAsSchool(school.schoolId(), () -> messages.feeReminders(due.plusDays(14)))).isEqualTo(1);
        JsonNode reminder = messagesOfType("FEE_REMINDER").get(0);
        assertThat(phones(reminder)).containsExactly(ashaPhone);
        assertThat(reminder.path("message").asString()).contains("400,000").contains(invoice.path("invoiceNumber").asString());
        assertThat(messagesOfType("FEE_OVERDUE").get(0).path("message").asString()).contains("14");

        // a paid invoice gets no more reminders
        fx.pay(asha, 400_000, "CASH", null);
        assertThat(TenantContext.callAsSchool(school.schoolId(), () -> messages.feeReminders(due.plusDays(21)))).isZero();

        // absence: one SMS per student per day
        assertThat(TenantContext.callAsSchool(school.schoolId(), () -> messages.studentAbsent(java.util.UUID.fromString(juma), LocalDate.of(2027, 3, 3)))).isTrue();
        assertThat(TenantContext.callAsSchool(school.schoolId(), () -> messages.studentAbsent(java.util.UUID.fromString(juma), LocalDate.of(2027, 3, 3)))).isFalse();
        assertThat(phones(messagesOfType("STUDENT_ABSENT").get(0))).containsExactly(jumaPhone);

        // preferences of the signed-in user
        JsonNode prefs = api.get("/api/v1/communications/preferences", admin).expect(200).data();
        assertThat(prefs.findValuesAsString("type")).contains("FEE_REMINDER", "BULK");
        JsonNode updated = api.put("/api/v1/communications/preferences", Map.of("preferences",
                List.of(Map.of("type", "BULK", "enabled", false))), admin).expect(200).data();
        for (JsonNode p : updated) {
            assertThat(p.path("enabled").asBoolean()).isEqualTo(!p.path("type").asString().equals("BULK"));
        }
        api.put("/api/v1/communications/preferences", Map.of("preferences", List.of(Map.of("type", "NOPE", "enabled", false))), admin)
                .expect(422);
    }
}
