package com.schoolmanagement.students.integration;

import com.schoolmanagement.students.events.StudentAdmittedEvent;
import com.schoolmanagement.students.events.StudentEnrolledEvent;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@RecordApplicationEvents
class StudentAdmissionIntegrationTest {

    @Autowired
    TestApi api;

    @Autowired
    ApplicationEvents events;

    TestApi.OnboardedSchool school;
    StudentFixtures fx;
    Map<String, String> classes;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Arusha");
        fx = new StudentFixtures(api, school.adminToken());
        classes = fx.generateClasses(fx.currentYearId());
    }

    @Test
    void admissionGeneratesSequentialNumbersGuardiansAndTheFirstEnrollment() {
        JsonNode first = fx.admit(classes.get("Form 1A"), "Neema", "Mushi");
        JsonNode second = fx.admit(classes.get("Form 1A"), "Baraka", "Lyimo");
        int year = LocalDate.now(ZoneId.of("Africa/Dar_es_Salaam")).getYear();
        assertThat(first.path("admissionNumber").asString()).isEqualTo(school.code() + "/" + year + "/0001");
        assertThat(second.path("admissionNumber").asString()).isEqualTo(school.code() + "/" + year + "/0002");
        assertThat(first.path("status").asString()).isEqualTo("ACTIVE");
        assertThat(first.path("currentEnrollment").path("className").asString()).isEqualTo("Form 1A");
        assertThat(first.path("currentEnrollment").path("academicYearName").asString()).isEqualTo("2027");
        assertThat(first.path("address").path("region").asString()).isEqualTo("Arusha");
        JsonNode guardian = first.path("guardians").get(0);
        assertThat(guardian.path("primaryContact").asBoolean()).isTrue();
        assertThat(guardian.path("feeResponsible").asBoolean()).isTrue();
        assertThat(guardian.path("phone").asString()).startsWith("+255");

        assertThat(events.stream(StudentAdmittedEvent.class)
                .filter(e -> e.schoolId().equals(school.schoolId()))).hasSize(2);
        assertThat(events.stream(StudentEnrolledEvent.class)
                .filter(e -> e.schoolId().equals(school.schoolId()))).hasSize(2);

        String id = first.path("id").asString();
        JsonNode history = api.get("/api/v1/students/" + id + "/enrollments", school.adminToken()).expect(200).data();
        assertThat(history).hasSize(1);
        assertThat(history.get(0).path("status").asString()).isEqualTo("ACTIVE");
    }

    @Test
    void siblingsShareTheirGuardianAndPrimaryContactCanBeChanged() {
        String phone = TestApi.randomPhone()[0];
        JsonNode first = fx.admit(classes.get("Form 1A"), "Neema", "Mushi", phone);
        JsonNode sibling = fx.admit(classes.get("Form 2B"), "Amani", "Mushi", phone);
        String guardianId = first.path("guardians").get(0).path("guardianId").asString();
        assertThat(sibling.path("guardians").get(0).path("guardianId").asString()).isEqualTo(guardianId);
        JsonNode found = api.get("/api/v1/students/guardians?q=" + phone, school.adminToken()).expect(200).body();
        assertThat(found.path("content").get(0).path("studentCount").asLong()).isEqualTo(2);
        JsonNode children = api.get("/api/v1/students/guardians/" + guardianId + "/students", school.adminToken()).expect(200).data();
        assertThat(children.findValuesAsString("firstName")).containsExactlyInAnyOrder("Neema", "Amani");

        // add the father as the new primary contact (one-primary unique index)
        String studentId = first.path("id").asString();
        Map<String, Object> father = StudentFixtures.guardian("Joseph", "Mushi", TestApi.randomPhone()[0], "FATHER", true);
        JsonNode links = api.post("/api/v1/students/" + studentId + "/guardians", father, school.adminToken()).expect(201).data();
        assertThat(links).hasSize(2);
        assertThat(links.get(0).path("firstName").asString()).isEqualTo("Joseph");
        assertThat(links.get(0).path("primaryContact").asBoolean()).isTrue();
        assertThat(links.get(1).path("primaryContact").asBoolean()).isFalse();

        // switch back, then removing the primary contact is refused while another guardian exists
        api.put("/api/v1/students/" + studentId + "/guardians/" + guardianId,
                Map.of("relationship", "MOTHER", "primaryContact", true, "feeResponsible", true), school.adminToken()).expect(200);
        JsonNode refused = api.delete("/api/v1/students/" + studentId + "/guardians/" + guardianId, school.adminToken())
                .expect(422).body();
        assertThat(refused.path("code").asString()).isEqualTo("PRIMARY_CONTACT_REQUIRED");
        String fatherId = links.get(0).path("guardianId").asString();
        JsonNode remaining = api.delete("/api/v1/students/" + studentId + "/guardians/" + fatherId, school.adminToken())
                .expect(200).data();
        assertThat(remaining).hasSize(1);
        assertThat(remaining.get(0).path("primaryContact").asBoolean()).isTrue();
    }

    @Test
    void admissionIsValidated() {
        Map<String, Object> noGuardian = StudentFixtures.admission(classes.get("Form 1A"), "A", "B", List.of());
        api.post("/api/v1/students", noGuardian, school.adminToken()).expect(400);

        Map<String, Object> manual = new LinkedHashMap<>(StudentFixtures.admission(classes.get("Form 1A"), "Asha", "Juma",
                List.of(StudentFixtures.guardian("Juma", "Ali", TestApi.randomPhone()[0], "FATHER", true))));
        manual.put("admissionNumber", "OLD-0042");
        assertThat(api.post("/api/v1/students", manual, school.adminToken()).expect(201).data()
                .path("admissionNumber").asString()).isEqualTo("OLD-0042");
        JsonNode duplicate = api.post("/api/v1/students", manual, school.adminToken()).expect(422).body();
        assertThat(duplicate.path("code").asString()).isEqualTo("ADMISSION_NUMBER_TAKEN");

        Map<String, Object> badPhone = StudentFixtures.admission(classes.get("Form 1A"), "A", "B",
                List.of(StudentFixtures.guardian("C", "D", "12345", "FATHER", true)));
        assertThat(api.post("/api/v1/students", badPhone, school.adminToken()).expect(422).body().path("code").asString())
                .isEqualTo("INVALID_PHONE");

        Map<String, Object> unknownClass = StudentFixtures.admission("0190b7c1-0000-7000-8000-000000000000", "A", "B",
                List.of(StudentFixtures.guardian("C", "D", TestApi.randomPhone()[0], "FATHER", true)));
        api.post("/api/v1/students", unknownClass, school.adminToken()).expect(404);
    }

    @Test
    void listFiltersBySearchClassGradeAndStatus() {
        fx.admit(classes.get("Form 1A"), "Neema", "Mushi");
        fx.admit(classes.get("Form 1B"), "Baraka", "Lyimo");
        JsonNode third = fx.admit(classes.get("Standard 3A"), "Zawadi", "Kimaro");
        String token = school.adminToken();

        JsonNode all = api.get("/api/v1/students", token).expect(200).body();
        assertThat(all.path("totalElements").asLong()).isEqualTo(3);
        assertThat(all.path("content").get(0).path("firstName").asString()).isEqualTo("Baraka");
        assertThat(all.path("content").get(0).path("className").asString()).isEqualTo("Form 1B");
        assertThat(all.path("content").get(0).path("primaryContactPhone").asString()).startsWith("+255");

        assertThat(api.get("/api/v1/students?q=mush", token).body().path("totalElements").asLong()).isEqualTo(1);
        assertThat(api.get("/api/v1/students?q=neema mushi", token).body().path("totalElements").asLong()).isEqualTo(1);
        assertThat(api.get("/api/v1/students?q=" + school.code(), token).body().path("totalElements").asLong()).isEqualTo(3);
        assertThat(api.get("/api/v1/students?classId=" + classes.get("Form 1A"), token).body()
                .path("totalElements").asLong()).isEqualTo(1);
        String form1 = third.path("currentEnrollment").path("classId").asString();
        assertThat(form1).isNotBlank();
        String gradeF1 = gradeId("F1");
        assertThat(api.get("/api/v1/students?gradeLevelId=" + gradeF1, token).body().path("totalElements").asLong())
                .isEqualTo(2);
        assertThat(api.get("/api/v1/students?status=GRADUATED", token).body().path("totalElements").asLong()).isZero();
        assertThat(api.get("/api/v1/students?sort=lastName,desc", token).body().path("content").get(0)
                .path("lastName").asString()).isEqualTo("Mushi");
    }

    @Test
    void detailsAndAddressUpdatesAreAudited() {
        JsonNode student = fx.admit(classes.get("Form 1A"), "Neema", "Mushi");
        String id = student.path("id").asString();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("firstName", "Neema");
        details.put("middleName", "Grace");
        details.put("lastName", "Mushi");
        details.put("gender", "FEMALE");
        details.put("nationality", "Tanzanian");
        JsonNode updated = api.put("/api/v1/students/" + id, details, school.adminToken()).expect(200).data();
        assertThat(updated.path("fullName").asString()).isEqualTo("Neema Grace Mushi");
        JsonNode moved = api.put("/api/v1/students/" + id + "/address", Map.of("region", "Dodoma", "ward", "Makole"),
                school.adminToken()).expect(200).data();
        assertThat(moved.path("address").path("region").asString()).isEqualTo("Dodoma");
        assertThat(moved.path("address").path("district").isMissingNode()).isTrue();

        JsonNode logs = api.get("/api/v1/audit/activity-logs?entityId=" + id, school.adminToken()).expect(200).body();
        List<String> actions = logs.path("content").findValuesAsString("action");
        assertThat(actions).contains("CREATE", "UPDATE");
    }

    private String gradeId(String code) {
        for (JsonNode level : api.get("/api/v1/core/education-levels", school.adminToken()).data()) {
            for (JsonNode grade : level.path("gradeLevels")) {
                if (grade.path("code").asString().equals(code)) {
                    return grade.path("id").asString();
                }
            }
        }
        throw new IllegalStateException(code);
    }
}
