package com.schoolmanagement.core.integration;

import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class AcademicStructureApiIntegrationTest {

    @Autowired
    TestApi api;

    TestApi.OnboardedSchool school;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Dodoma");
    }

    @Test
    void academicYearLifecycle() {
        String token = school.adminToken();
        JsonNode year = api.post("/api/v1/core/academic-years",
                Map.of("name", "2028", "startDate", "2028-01-10", "endDate", "2028-12-08"), token).expect(201).data();
        String yearId = year.path("id").asString();
        assertThat(year.path("status").asString()).isEqualTo("PLANNED");

        api.post("/api/v1/core/academic-years/" + yearId + "/terms",
                Map.of("name", "Term 1", "termNumber", 1, "startDate", "2028-01-10", "endDate", "2028-06-09"), token).expect(201);
        JsonNode overlap = api.post("/api/v1/core/academic-years/" + yearId + "/terms",
                Map.of("name", "Term 2", "termNumber", 2, "startDate", "2028-06-01", "endDate", "2028-12-08"), token).expect(422).body();
        assertThat(overlap.path("code").asString()).isEqualTo("TERM_OVERLAP");
        JsonNode withTerms = api.post("/api/v1/core/academic-years/" + yearId + "/terms",
                Map.of("name", "Term 2", "termNumber", 2, "startDate", "2028-07-03", "endDate", "2028-12-08"), token).expect(201).data();
        String term1 = withTerms.path("terms").get(0).path("id").asString();

        // activating 2028 makes it current and 2027 no longer current
        api.post("/api/v1/core/academic-years/" + yearId + "/activate", null, token).expect(200);
        JsonNode years = api.get("/api/v1/core/academic-years", token).expect(200).data();
        long current = 0;
        for (JsonNode y : years) {
            if (y.path("current").asBoolean()) {
                current++;
                assertThat(y.path("name").asString()).isEqualTo("2028");
            }
        }
        assertThat(current).isEqualTo(1);

        JsonNode activated = api.post("/api/v1/core/terms/" + term1 + "/activate", null, token).expect(200).data();
        assertThat(activated.path("terms").get(0).path("status").asString()).isEqualTo("ACTIVE");

        api.post("/api/v1/core/academic-years/" + yearId + "/close", null, token).expect(200);
        api.post("/api/v1/core/academic-years/" + yearId + "/terms",
                Map.of("termNumber", 3, "startDate", "2028-12-01", "endDate", "2028-12-05"), token).expect(422);
    }

    @Test
    void classesPerYearGradeAndStream() {
        String token = school.adminToken();
        String yearId = api.get("/api/v1/core/academic-years", token).data().get(0).path("id").asString();
        String form1 = gradeId(token, "F1");
        List<String> streams = api.get("/api/v1/core/streams", token).data().findValuesAsString("id");

        JsonNode created = api.post("/api/v1/core/classes",
                Map.of("academicYearId", yearId, "gradeLevelId", form1, "streamId", streams.get(0), "capacity", 45),
                token).expect(201).data();
        assertThat(created.path("name").asString()).isEqualTo("Form 1A");
        api.post("/api/v1/core/classes", Map.of("academicYearId", yearId, "gradeLevelId", form1, "streamId", streams.get(0)),
                token).expect(422);

        JsonNode generated = api.post("/api/v1/core/classes/generate",
                Map.of("academicYearId", yearId, "gradeLevelIds", List.of(form1, gradeId(token, "F2"))), token).expect(201).data();
        assertThat(generated.findValuesAsString("name")).containsExactlyInAnyOrder("Form 1B", "Form 2A", "Form 2B");

        JsonNode listed = api.get("/api/v1/core/classes?academicYearId=" + yearId + "&gradeLevelId=" + form1, token).expect(200).data();
        assertThat(listed).hasSize(2);

        String classId = created.path("id").asString();
        JsonNode updated = api.put("/api/v1/core/classes/" + classId,
                Map.of("name", "Form 1 Alpha", "capacity", 40, "active", false), token).expect(200).data();
        assertThat(updated.path("status").asString()).isEqualTo("INACTIVE");
    }

    @Test
    void gradeCodesStayUniqueAcrossTheSchool() {
        String token = school.adminToken();
        String levelId = api.get("/api/v1/core/education-levels", token).data().get(1).path("id").asString();
        api.post("/api/v1/core/education-levels/" + levelId + "/grade-levels",
                Map.of("name", "Form 1 copy", "code", "F1", "sequenceNumber", 40), token).expect(422);
        api.post("/api/v1/core/education-levels/" + levelId + "/grade-levels",
                Map.of("name", "Pre-Unit", "code", "PREUNIT", "sequenceNumber", 3), token).expect(422);
        api.post("/api/v1/core/education-levels/" + levelId + "/grade-levels",
                Map.of("name", "Pre-Unit", "code", "PREUNIT", "sequenceNumber", 40), token).expect(201);
    }

    @Test
    void classroomsStreamsAndSettings() {
        String token = school.adminToken();
        JsonNode lab = api.post("/api/v1/core/classrooms",
                Map.of("name", "Chemistry Lab", "code", "lab1", "roomType", "LAB", "capacity", 40), token).expect(201).data();
        assertThat(lab.path("code").asString()).isEqualTo("LAB1");
        api.post("/api/v1/core/classrooms", Map.of("name", "Dup", "code", "LAB1"), token).expect(422);
        api.delete("/api/v1/core/classrooms/" + lab.path("id").asString(), token).expect(204);

        api.post("/api/v1/core/streams", Map.of("name", "Blue"), token).expect(201);
        api.post("/api/v1/core/streams", Map.of("name", "blue"), token).expect(422);

        api.put("/api/v1/core/school/settings",
                List.of(Map.of("key", "notifications.sms_enabled", "value", "maybe")), token).expect(422);
        JsonNode settings = api.put("/api/v1/core/school/settings",
                List.of(Map.of("key", "exam.pass_mark", "value", "30", "dataType", "NUMBER")), token).expect(200).data();
        assertThat(settings.findValuesAsString("key")).contains("exam.pass_mark", "school.timezone");
    }

    @Test
    void readOnlyUsersCannotChangeStructure() {
        String teacherPhone = TestApi.randomPhone()[0];
        String username = "teacher." + System.nanoTime();
        api.createUser(school.adminToken(), username, "Mwalimu2026", teacherPhone, "Teacher");
        String teacher = api.token(username, "Mwalimu2026");
        api.get("/api/v1/core/streams", teacher).expect(200);
        api.post("/api/v1/core/streams", Map.of("name", "C"), teacher).expect(403);
    }

    private String gradeId(String token, String code) {
        for (JsonNode level : api.get("/api/v1/core/education-levels", token).data()) {
            for (JsonNode grade : level.path("gradeLevels")) {
                if (grade.path("code").asString().equals(code)) {
                    return grade.path("id").asString();
                }
            }
        }
        throw new IllegalStateException(code);
    }
}
