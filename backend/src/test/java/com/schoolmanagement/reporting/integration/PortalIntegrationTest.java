package com.schoolmanagement.reporting.integration;

import com.schoolmanagement.support.CapturingOtpSender;
import com.schoolmanagement.support.FeeFixtures;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Parent and student portals: a parent only reaches their own children, a student only themself, across every portal
 * endpoint (overview, fees, receipts, pay now, results, assignments, timetable, calendar, announcements).
 */
@IntegrationTest
class PortalIntegrationTest {

    @Autowired
    TestApi api;

    @Autowired
    CapturingOtpSender otp;

    TestApi.OnboardedSchool school;
    String admin;
    FeeFixtures fx;
    Map<String, String> classes;
    String neema;
    String baraka;
    String[] neemaPhone;
    String parent;
    String student;
    String neemaPayment;
    String barakaPayment;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Portal");
        admin = school.adminToken();
        fx = new FeeFixtures(api, admin);
        String yearId = fx.currentYear().path("id").asString();
        String term1 = fx.terms().get(0);
        classes = fx.generateClasses(yearId);
        api.post("/api/v1/core/terms/" + term1 + "/activate", null, admin).expect(200);
        fx.activeStructure(yearId, classes.get("grade:Form 1A"), "Form 1 fees",
                List.of(FeeFixtures.item(fx.categories().get("TUITION"), term1, 300_000)));

        neemaPhone = TestApi.randomPhone();
        neema = fx.admit(classes.get("Form 1A"), "Neema", "Mushi", false, neemaPhone[0]);
        baraka = fx.admit(classes.get("Form 1B"), "Baraka", "Mollel", false, TestApi.randomPhone()[0]);
        api.post("/api/v1/finance/invoices/generate", Map.of("termId", term1), admin).expect(200);
        neemaPayment = fx.pay(neema, 100_000, "CASH", null).path("id").asString();
        barakaPayment = fx.pay(baraka, 50_000, "CASH", null).path("id").asString();

        parent = parentLogin(admin, neema, neemaPhone);
        String username = "baraka" + school.code().toLowerCase();
        api.post("/api/v1/students/" + baraka + "/portal-account", Map.of("username", username, "password", "Mwanafunzi2026"),
                admin).expect(201);
        student = api.token(username, "Mwanafunzi2026");
    }

    /** Creates the portal account of the student's primary guardian and signs in with phone + SMS code. */
    private String parentLogin(String adminToken, String studentId, String[] phone) {
        String guardianId = api.get("/api/v1/students/" + studentId, adminToken).expect(200).data()
                .path("guardians").get(0).path("guardianId").asString();
        api.post("/api/v1/students/guardians/" + guardianId + "/portal-account", null, adminToken).expect(201);
        api.post("/api/v1/auth/otp/request", Map.of("phone", phone[0]), null).expect(200);
        String code = otp.lastCode(phone[1]).orElseThrow();
        return api.post("/api/v1/auth/otp/verify", Map.of("phone", phone[0], "code", code), null).expect(200)
                .data().path("accessToken").asString();
    }

    private String portal(String studentId, String path) {
        return "/api/v1/portal/students/" + studentId + path;
    }

    private MvcResult download(String path, String token) {
        return api.raw(MockMvcRequestBuilders.get(path), token);
    }

    @Test
    void parentSeesOnlyTheirOwnChildren() {
        JsonNode children = api.get("/api/v1/portal/children", parent).expect(200).data();
        assertThat(children).hasSize(1);
        assertThat(children.get(0).path("studentId").asString()).isEqualTo(neema);
        assertThat(children.get(0).path("className").asString()).isEqualTo("Form 1A");
        assertThat(children.get(0).path("self").asBoolean()).isFalse();

        JsonNode overview = api.get(portal(neema, "/overview"), parent).expect(200).data();
        assertThat(overview.path("termName").asString()).isEqualTo("Term 1");
        assertThat(overview.path("child").path("gradeLevelName").asString()).isEqualTo("Form 1");
        assertThat(overview.path("fees").path("balance").decimalValue()).isEqualByComparingTo("200000");
        assertThat(overview.path("fees").path("termBilled").decimalValue()).isEqualByComparingTo("300000");
        assertThat(overview.path("fees").path("termPaid").decimalValue()).isEqualByComparingTo("100000");
        assertThat(overview.path("fees").path("percentPaid").decimalValue()).isEqualByComparingTo("33.33");
        assertThat(overview.path("fees").path("controlNumber").asString()).isNotBlank();
        assertThat(overview.path("results")).isEmpty();
        assertThat(overview.path("examNumbers")).isEmpty();

        // someone else's child: every portal endpoint refuses
        for (String path : List.of("/overview", "/fees", "/report-cards", "/assignments", "/timetable", "/announcements",
                "/calendar?from=2027-03-01&to=2027-03-31", "/payments/" + barakaPayment + "/receipt")) {
            api.get(portal(baraka, path), parent).expect(403);
        }
        // staff without a portal role cannot use the portal
        api.get("/api/v1/portal/children", admin).expect(403);
        api.get(portal(neema, "/overview"), admin).expect(403);
    }

    @Test
    void parentSeesFeesDownloadsReceiptsAndPaysNow() {
        JsonNode fees = api.get(portal(neema, "/fees"), parent).expect(200).data();
        assertThat(fees.path("statement").path("balance").decimalValue()).isEqualByComparingTo("200000");
        assertThat(fees.path("statement").path("invoices")).hasSize(1);
        assertThat(fees.path("statement").path("payments")).hasSize(1);
        assertThat(fees.path("mobileMethods").findValuesAsString("code")).contains("MPESA").doesNotContain("CASH");

        MvcResult receipt = download(portal(neema, "/payments/" + neemaPayment + "/receipt"), parent);
        assertThat(receipt.getResponse().getStatus()).isEqualTo(200);
        assertThat(new String(receipt.getResponse().getContentAsByteArray(), 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
        // another child's payment through one's own child: not found
        assertThat(download(portal(neema, "/payments/" + barakaPayment + "/receipt"), parent).getResponse().getStatus()).isEqualTo(404);

        Map<String, Object> pay = new LinkedHashMap<>();
        pay.put("amount", 50_000);
        pay.put("phone", neemaPhone[0]);
        pay.put("methodCode", "MPESA");
        JsonNode pushed = api.post(portal(neema, "/payments/mobile"), pay, parent).expect(200).data();
        assertThat(pushed.path("status").asString()).isEqualTo("COMPLETED"); // the development gateway pays at once
        assertThat(api.get(portal(neema, "/overview"), parent).expect(200).data().path("fees").path("balance").decimalValue())
                .isEqualByComparingTo("150000");
        api.post(portal(baraka, "/payments/mobile"), pay, parent).expect(403);
        // too small an amount is refused by validation
        pay.put("amount", 10);
        api.post(portal(neema, "/payments/mobile"), pay, parent).expect(400);
    }

    @Test
    void studentSeesOnlyThemself() {
        JsonNode children = api.get("/api/v1/portal/children", student).expect(200).data();
        assertThat(children).hasSize(1);
        assertThat(children.get(0).path("studentId").asString()).isEqualTo(baraka);
        assertThat(children.get(0).path("self").asBoolean()).isTrue();

        assertThat(api.get(portal(baraka, "/overview"), student).expect(200).data().path("child").path("self").asBoolean()).isTrue();
        assertThat(api.get(portal(baraka, "/fees"), student).expect(200).data().path("statement").path("balance").decimalValue())
                .isEqualByComparingTo("250000");
        assertThat(api.get(portal(baraka, "/report-cards"), student).expect(200).data()).isEmpty();
        assertThat(api.get(portal(baraka, "/assignments"), student).expect(200).data()).isEmpty();
        api.get(portal(baraka, "/timetable"), student).expect(404); // nothing published yet

        api.get(portal(neema, "/overview"), student).expect(403);
        api.get(portal(neema, "/fees"), student).expect(403);
        // paying is for parents
        api.post(portal(baraka, "/payments/mobile"), Map.of("amount", 50_000, "phone", "0754000111", "methodCode", "MPESA"), student)
                .expect(403);
    }

    @Test
    void calendarAndAnnouncementsFollowTheChildsAudience() {
        event("Form 1A parents meeting", List.of(Map.of("type", "CLASS", "classId", classes.get("Form 1A"))));
        event("Form 1B trip", List.of(Map.of("type", "CLASS", "classId", classes.get("Form 1B"))));
        event("Staff briefing", List.of(Map.of("type", "STAFF")));
        event("Sports day", List.of(Map.of("type", "ALL")));
        api.post("/api/v1/events/holidays", Map.of("name", "Karume Day", "startDate", "2027-04-07", "endDate", "2027-04-07"), admin)
                .expect(201);
        announce("Closing day", List.of(Map.of("type", "PARENTS")));
        announce("Form 1B notice", List.of(Map.of("type", "CLASS", "classId", classes.get("Form 1B"))));

        JsonNode calendar = api.get(portal(neema, "/calendar?from=2027-03-01&to=2027-04-30"), parent).expect(200).data();
        assertThat(calendar.findValuesAsString("title"))
                .contains("Form 1A parents meeting", "Sports day", "Karume Day")
                .doesNotContain("Form 1B trip", "Staff briefing");
        assertThat(api.get(portal(neema, "/announcements"), parent).expect(200).data().findValuesAsString("title"))
                .contains("Closing day").doesNotContain("Form 1B notice");
        assertThat(api.get(portal(baraka, "/announcements"), student).expect(200).data().findValuesAsString("title"))
                .contains("Form 1B notice");
        api.get(portal(neema, "/calendar?from=2027-01-01&to=2027-12-31"), parent).expect(422); // at most 120 days
    }

    @Test
    void anotherSchoolsParentCannotReachThisSchool() {
        TestApi.OnboardedSchool other = api.onboardSchool("PortalOther");
        FeeFixtures otherFx = new FeeFixtures(api, other.adminToken());
        Map<String, String> otherClasses = otherFx.generateClasses(otherFx.currentYear().path("id").asString());
        String[] phone = TestApi.randomPhone();
        String otherChild = otherFx.admit(otherClasses.get("Form 1A"), "Zawadi", "Kimaro", false, phone[0]);
        String otherParent = parentLogin(other.adminToken(), otherChild, phone);

        api.get(portal(otherChild, "/overview"), otherParent).expect(200);
        api.get(portal(neema, "/overview"), otherParent).expect(403);
        api.get(portal(neema, "/fees"), otherParent).expect(403);
        assertThat(api.get("/api/v1/portal/children", otherParent).expect(200).data().findValuesAsString("studentId"))
                .containsExactly(otherChild);
    }

    private void event(String title, List<Map<String, Object>> audiences) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("type", "MEETING");
        body.put("start", "2027-03-10T09:00:00+03:00");
        body.put("end", "2027-03-10T12:00:00+03:00");
        body.put("location", "School hall");
        body.put("notifyParents", false);
        body.put("audiences", audiences);
        api.post("/api/v1/events", body, admin).expect(201);
    }

    private void announce(String title, List<Map<String, Object>> audiences) {
        String id = api.post("/api/v1/events/announcements", Map.of("title", title, "content", title + " details", "sendSms", false,
                "audiences", audiences), admin).expect(201).data().path("id").asString();
        api.post("/api/v1/events/announcements/" + id + "/publish", null, admin).expect(200);
    }
}
