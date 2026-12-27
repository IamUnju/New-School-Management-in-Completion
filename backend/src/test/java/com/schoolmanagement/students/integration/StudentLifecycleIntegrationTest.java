package com.schoolmanagement.students.integration;

import com.schoolmanagement.support.CapturingOtpSender;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class StudentLifecycleIntegrationTest {

    @Autowired
    TestApi api;

    @Autowired
    CapturingOtpSender otp;

    TestApi.OnboardedSchool school;
    StudentFixtures fx;
    Map<String, String> classes;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Moshi");
        fx = new StudentFixtures(api, school.adminToken());
        classes = fx.generateClasses(fx.currentYearId());
    }

    @Test
    void transferBetweenClassesIsRecordedAndRespectsCapacity() {
        String token = school.adminToken();
        String id = fx.admit(classes.get("Form 1A"), "Neema", "Mushi").path("id").asString();
        JsonNode transfers = api.post("/api/v1/students/" + id + "/transfers",
                Map.of("toClassId", classes.get("Form 1B"), "reason", "Balancing classes"), token).expect(201).data();
        assertThat(transfers).hasSize(1);
        assertThat(transfers.get(0).path("fromClassName").asString()).isEqualTo("Form 1A");
        assertThat(transfers.get(0).path("toClassName").asString()).isEqualTo("Form 1B");
        JsonNode profile = api.get("/api/v1/students/" + id, token).expect(200).data();
        assertThat(profile.path("currentEnrollment").path("className").asString()).isEqualTo("Form 1B");
        // still one enrollment for the year: history is never duplicated
        assertThat(api.get("/api/v1/students/" + id + "/enrollments", token).data()).hasSize(1);

        api.post("/api/v1/students/" + id + "/transfers", Map.of("toClassId", classes.get("Form 1B")), token).expect(422);

        // a class with capacity 1 that is already full
        api.put("/api/v1/core/classes/" + classes.get("Form 2A"), Map.of("name", "Form 2A", "capacity", 1, "active", true),
                token).expect(200);
        fx.admit(classes.get("Form 2A"), "Asha", "Juma");
        JsonNode full = api.post("/api/v1/students/" + id + "/transfers", Map.of("toClassId", classes.get("Form 2A")), token)
                .expect(422).body();
        assertThat(full.path("code").asString()).isEqualTo("CLASS_FULL");
    }

    @Test
    void leavingTheSchoolClosesTheEnrollmentAndReAdmissionReopensIt() {
        String token = school.adminToken();
        String id = fx.admit(classes.get("Form 3A"), "Baraka", "Lyimo").path("id").asString();
        JsonNode left = api.post("/api/v1/students/" + id + "/leave",
                Map.of("outcome", "TRANSFERRED_OUT", "reason", "Family moved to Mwanza"), token).expect(200).data();
        assertThat(left.path("status").asString()).isEqualTo("TRANSFERRED_OUT");
        JsonNode history = api.get("/api/v1/students/" + id + "/enrollments", token).data();
        assertThat(history.get(0).path("status").asString()).isEqualTo("TRANSFERRED");
        JsonNode transfers = api.get("/api/v1/students/" + id + "/transfers", token).data();
        assertThat(transfers.get(0).path("leftSchool").asBoolean()).isTrue();
        assertThat(transfers.get(0).path("reason").asString()).contains("Mwanza");

        api.post("/api/v1/students/" + id + "/status", Map.of("status", "SUSPENDED"), token).expect(422);
        api.post("/api/v1/students/" + id + "/leave", Map.of("outcome", "DROPPED", "reason", "x"), token).expect(422);

        JsonNode back = api.post("/api/v1/students/" + id + "/enrollments",
                Map.of("classId", classes.get("Form 3B"), "boarder", true), token).expect(201).data();
        assertThat(back).hasSize(1);
        assertThat(back.get(0).path("status").asString()).isEqualTo("ACTIVE");
        assertThat(back.get(0).path("className").asString()).isEqualTo("Form 3B");
        assertThat(back.get(0).path("boarder").asBoolean()).isTrue();
        assertThat(api.get("/api/v1/students/" + id, token).data().path("status").asString()).isEqualTo("ACTIVE");

        JsonNode twice = api.post("/api/v1/students/" + id + "/enrollments", Map.of("classId", classes.get("Form 3A")), token)
                .expect(422).body();
        assertThat(twice.path("code").asString()).isEqualTo("ALREADY_ENROLLED");
    }

    @Test
    void suspendAndReinstate() {
        String token = school.adminToken();
        String id = fx.admit(classes.get("Form 1A"), "Neema", "Mushi").path("id").asString();
        assertThat(api.post("/api/v1/students/" + id + "/status", Map.of("status", "SUSPENDED", "reason", "Fighting"), token)
                .expect(200).data().path("status").asString()).isEqualTo("SUSPENDED");
        api.post("/api/v1/students/" + id + "/transfers", Map.of("toClassId", classes.get("Form 1B")), token).expect(422);
        assertThat(api.post("/api/v1/students/" + id + "/status", Map.of("status", "ACTIVE"), token)
                .expect(200).data().path("status").asString()).isEqualTo("ACTIVE");
    }

    @Test
    void parentPortalAccountSignsInWithPhoneAndCode() {
        String token = school.adminToken();
        String[] phone = TestApi.randomPhone();
        JsonNode student = fx.admit(classes.get("Form 1A"), "Neema", "Mushi", phone[0]);
        String guardianId = student.path("guardians").get(0).path("guardianId").asString();
        JsonNode guardian = api.post("/api/v1/students/guardians/" + guardianId + "/portal-account", null, token)
                .expect(201).data();
        assertThat(guardian.path("hasPortalAccount").asBoolean()).isTrue();
        api.post("/api/v1/students/guardians/" + guardianId + "/portal-account", null, token).expect(422);

        api.post("/api/v1/auth/otp/request", Map.of("phone", phone[0]), null).expect(200);
        String code = otp.lastCode(phone[1]).orElseThrow();
        JsonNode login = api.post("/api/v1/auth/otp/verify", Map.of("phone", phone[0], "code", code), null).expect(200).data();
        assertThat(login.path("user").path("permissions").toString()).contains("PORTAL_PARENT_ACCESS");
    }

    @Test
    void studentPortalAccountUsesTheAdmissionNumber() {
        String token = school.adminToken();
        JsonNode student = fx.admit(classes.get("Form 4A"), "Zawadi", "Kimaro");
        String id = student.path("id").asString();
        JsonNode withAccount = api.post("/api/v1/students/" + id + "/portal-account", Map.of("password", "Mwanafunzi2026"),
                token).expect(201).data();
        assertThat(withAccount.path("hasPortalAccount").asBoolean()).isTrue();
        String username = student.path("admissionNumber").asString().toLowerCase().replace('/', '-');
        assertThat(api.login(username, "Mwanafunzi2026").path("user").path("permissions").toString())
                .contains("PORTAL_STUDENT_ACCESS");
    }

    @Test
    void permissionsAreEnforced() {
        String teacherToken = teacher();
        String id = fx.admit(classes.get("Form 1A"), "Neema", "Mushi").path("id").asString();
        api.get("/api/v1/students/" + id, teacherToken).expect(200);
        api.post("/api/v1/students", StudentFixtures.admission(classes.get("Form 1A"), "A", "B",
                java.util.List.of(StudentFixtures.guardian("C", "D", TestApi.randomPhone()[0], "FATHER", true))),
                teacherToken).expect(403);
        api.post("/api/v1/students/" + id + "/transfers", Map.of("toClassId", classes.get("Form 1B")), teacherToken).expect(403);
        api.post("/api/v1/students/" + id + "/leave", Map.of("outcome", "DROPPED", "reason", "x"), teacherToken).expect(403);
        api.get("/api/v1/students/" + id + "/medical-records", teacherToken).expect(403);
        api.post("/api/v1/students/promotions/preview", Map.of("fromAcademicYearId", fx.currentYearId(),
                "toAcademicYearId", fx.currentYearId()), teacherToken).expect(403);
        api.get("/api/v1/students", null).expect(401);
    }

    private String teacher() {
        String username = "teacher." + school.code().toLowerCase();
        api.createUser(school.adminToken(), username, "Mwalimu2026", null, "Teacher");
        return api.token(username, "Mwalimu2026");
    }
}
