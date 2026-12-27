package com.schoolmanagement.students.integration;

import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class PromotionIntegrationTest {

    @Autowired
    TestApi api;

    TestApi.OnboardedSchool school;
    StudentFixtures fx;
    String year2027;
    String year2028;
    Map<String, String> classes2027;
    Map<String, String> classes2028;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Iringa");
        fx = new StudentFixtures(api, school.adminToken());
        year2027 = fx.currentYearId();
        classes2027 = fx.generateClasses(year2027);
        year2028 = fx.createYear("2028", LocalDate.of(2028, 1, 10), LocalDate.of(2028, 12, 8));
    }

    private Map<String, Object> request(List<Map<String, Object>> decisions) {
        Map<String, Object> body = new HashMap<>();
        body.put("fromAcademicYearId", year2027);
        body.put("toAcademicYearId", year2028);
        if (decisions != null) {
            body.put("decisions", decisions);
        }
        return body;
    }

    private static JsonNode row(JsonNode preview, String studentId) {
        for (JsonNode r : preview.path("rows")) {
            if (r.path("studentId").asString().equals(studentId)) {
                return r;
            }
        }
        throw new IllegalStateException("No preview row for " + studentId);
    }

    @Test
    void previewThenConfirmPromotesRepeatsAndGraduates() {
        String token = school.adminToken();
        String neema = fx.admit(classes2027.get("Form 1A"), "Neema", "Mushi").path("id").asString();
        String baraka = fx.admit(classes2027.get("Form 1B"), "Baraka", "Lyimo").path("id").asString();
        String asha = fx.admit(classes2027.get("Form 1A"), "Asha", "Juma").path("id").asString();
        String zawadi = fx.admit(classes2027.get("Form 6A"), "Zawadi", "Kimaro").path("id").asString();
        String std7 = fx.admit(classes2027.get("Standard 7B"), "Juma", "Hassan").path("id").asString();

        // next year has no classes yet: everyone who stays needs a class
        JsonNode noClasses = api.post("/api/v1/students/promotions/preview", request(null), token).expect(200).data();
        assertThat(row(noClasses, neema).path("problem").asString()).isEqualTo("NO_TARGET_CLASS");
        assertThat(row(noClasses, zawadi).path("decision").asString()).isEqualTo("GRADUATE");
        assertThat(row(noClasses, zawadi).path("problem").isMissingNode()).isTrue();

        classes2028 = fx.generateClasses(year2028);
        JsonNode preview = api.post("/api/v1/students/promotions/preview", request(null), token).expect(200).data();
        assertThat(preview.path("rows")).hasSize(5);
        assertThat(row(preview, neema).path("decision").asString()).isEqualTo("PROMOTE");
        assertThat(row(preview, neema).path("targetClassName").asString()).isEqualTo("Form 2A");
        assertThat(row(preview, baraka).path("targetClassName").asString()).isEqualTo("Form 2B");
        assertThat(row(preview, std7).path("targetClassName").asString()).isEqualTo("Form 1B");
        assertThat(row(preview, zawadi).path("finalGrade").asBoolean()).isTrue();
        // the preview changes nothing
        assertThat(api.get("/api/v1/students/" + neema + "/enrollments", token).data()).hasSize(1);

        JsonNode result = api.post("/api/v1/students/promotions", request(List.of(
                Map.of("studentId", asha, "decision", "REPEAT"),
                Map.of("studentId", baraka, "decision", "PROMOTE", "targetClassId", classes2028.get("Form 2A"))
        )), token).expect(200).data();
        assertThat(result.path("promoted").asInt()).isEqualTo(3);
        assertThat(result.path("repeated").asInt()).isEqualTo(1);
        assertThat(result.path("graduated").asInt()).isEqualTo(1);
        assertThat(result.path("skipped").asInt()).isZero();

        JsonNode history = api.get("/api/v1/students/" + neema + "/enrollments", token).data();
        assertThat(history).hasSize(2);
        assertThat(history.get(0).path("academicYearName").asString()).isEqualTo("2028");
        assertThat(history.get(0).path("className").asString()).isEqualTo("Form 2A");
        assertThat(history.get(0).path("status").asString()).isEqualTo("ACTIVE");
        assertThat(history.get(1).path("status").asString()).isEqualTo("PROMOTED");
        assertThat(api.get("/api/v1/students/" + baraka + "/enrollments", token).data().get(0)
                .path("className").asString()).isEqualTo("Form 2A");
        JsonNode repeater = api.get("/api/v1/students/" + asha + "/enrollments", token).data();
        assertThat(repeater.get(0).path("className").asString()).isEqualTo("Form 1A");
        assertThat(repeater.get(1).path("status").asString()).isEqualTo("REPEATED");
        assertThat(api.get("/api/v1/students/" + zawadi, token).data().path("status").asString()).isEqualTo("GRADUATED");

        // running again changes nothing: everyone who moved is already enrolled in 2028, graduates have no active enrollment
        JsonNode again = api.post("/api/v1/students/promotions", request(null), token).expect(200).data();
        assertThat(again.path("promoted").asInt()).isZero();
        assertThat(again.path("graduated").asInt()).isZero();
    }

    @Test
    void invalidRunsAreRejected() {
        String token = school.adminToken();
        String neema = fx.admit(classes2027.get("Form 6A"), "Neema", "Mushi").path("id").asString();
        classes2028 = fx.generateClasses(year2028);
        Map<String, Object> sameYear = new HashMap<>(request(null));
        sameYear.put("toAcademicYearId", year2027);
        api.post("/api/v1/students/promotions/preview", sameYear, token).expect(422);
        Map<String, Object> backwards = new HashMap<>();
        backwards.put("fromAcademicYearId", year2028);
        backwards.put("toAcademicYearId", year2027);
        assertThat(api.post("/api/v1/students/promotions/preview", backwards, token).expect(422).body()
                .path("code").asString()).isEqualTo("PROMOTION_YEAR_ORDER");

        JsonNode skipped = api.post("/api/v1/students/promotions",
                request(List.of(Map.of("studentId", neema, "decision", "PROMOTE"))), token).expect(200).data();
        assertThat(skipped.path("skippedStudents").get(0).path("reason").asString()).isEqualTo("FINAL_GRADE");
        JsonNode wrongClass = api.post("/api/v1/students/promotions", request(List.of(Map.of("studentId", neema,
                "decision", "REPEAT", "targetClassId", classes2028.get("Form 1A")))), token).expect(200).data();
        assertThat(wrongClass.path("skippedStudents").get(0).path("reason").asString()).isEqualTo("TARGET_CLASS_GRADE");
    }
}
