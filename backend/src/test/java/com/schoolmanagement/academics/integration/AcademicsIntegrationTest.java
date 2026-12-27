package com.schoolmanagement.academics.integration;

import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class AcademicsIntegrationTest {

    @Autowired
    TestApi api;

    TestApi.OnboardedSchool school;
    String token;
    String yearId;
    Map<String, String> classes = new HashMap<>();
    Map<String, String> subjects = new HashMap<>();

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Bukoba");
        token = school.adminToken();
        api.awaitAcademicDefaults(token);
        yearId = api.get("/api/v1/core/academic-years", token).data().get(0).path("id").asString();
        api.post("/api/v1/core/classes/generate", Map.of("academicYearId", yearId), token).expect(201);
        api.get("/api/v1/core/classes?academicYearId=" + yearId, token).data()
                .forEach(c -> classes.put(c.path("name").asString(), c.path("id").asString()));
        api.get("/api/v1/academics/subjects", token).data()
                .forEach(s -> subjects.put(s.path("code").asString(), s.path("id").asString()));
    }

    private JsonNode classSubjects(String className) {
        return api.get("/api/v1/academics/class-subjects?academicYearId=" + yearId + "&classId=" + classes.get(className), token)
                .expect(200).data();
    }

    private String admit(String className, String first) {
        Map<String, Object> body = Map.of("student", Map.of("firstName", first, "lastName", "Test"), "classId", classes.get(className),
                "guardians", List.of(Map.of("guardian", Map.of("firstName", "P", "lastName", "Test", "phone", TestApi.randomPhone()[0]),
                        "relationship", "MOTHER", "primaryContact", true)));
        String id = api.post("/api/v1/students", body, token).expect(201).data().path("id").asString();
        return api.get("/api/v1/students/" + id + "/enrollments", token).data().get(0).path("id").asString();
    }

    @Test
    void newSchoolsGetTanzanianDefaultsAndSetupIsIdempotent() {
        assertThat(subjects).containsKeys("KIS", "ENG", "MAT", "BMA", "PHY", "CHE", "BIO", "GS", "AMA", "LIT");
        JsonNode curriculum = api.get("/api/v1/academics/curriculums", token).data().get(0);
        assertThat(curriculum.path("code").asString()).isEqualTo("TZ-NC");
        assertThat(curriculum.path("levelIds")).hasSize(4);
        assertThat(api.get("/api/v1/academics/combinations", token).data().findValuesAsString("code"))
                .contains("PCM", "PCB", "EGM", "HGL", "HKL");
        JsonNode again = api.post("/api/v1/academics/setup/defaults", null, token).expect(200).data();
        assertThat(again.path("subjectsCreated").asInt()).isZero();
        assertThat(again.path("curriculumSubjectsCreated").asInt()).isZero();
        assertThat(again.path("combinationsCreated").asInt()).isZero();
        assertThat(api.post("/api/v1/academics/subjects", Map.of("code", "kis", "name", "Duplicate"), token).expect(422)
                .body().path("code").asString()).isEqualTo("SUBJECT_EXISTS");
    }

    @Test
    void classSubjectsComeFromTheCurriculumWithTheirWeeklyLoad() {
        JsonNode generated = api.post("/api/v1/academics/class-subjects/generate", Map.of("academicYearId", yearId), token)
                .expect(201).data();
        assertThat(generated.size()).isGreaterThan(100);
        JsonNode form1 = classSubjects("Form 1A");
        assertThat(form1.findValuesAsString("subjectCode"))
                .containsExactlyInAnyOrder("CIV", "HIS", "GEO", "KIS", "ENG", "BIO", "BMA", "CHE", "PHY");
        for (JsonNode cs : form1) {
            assertThat(cs.path("compulsory").asBoolean()).isTrue();
            if (cs.path("subjectCode").asString().equals("BIO")) {
                assertThat(cs.path("doublePeriods").asInt()).isEqualTo(1);
                assertThat(cs.path("requiresRoomType").asString()).isEqualTo("LAB");
            }
        }
        assertThat(classSubjects("Standard 1A").findValuesAsString("subjectCode")).contains("MAT", "SCT", "KIS").doesNotContain("BMA");
        // A-Level classes get General Studies; principal subjects come from their students' combinations
        assertThat(classSubjects("Form 5A").findValuesAsString("subjectCode")).containsExactly("GS");

        // generating again adds nothing
        assertThat(api.post("/api/v1/academics/class-subjects/generate", Map.of("academicYearId", yearId), token).data()).isEmpty();
        // invalid load
        String bio = form1.findParents("subjectCode").stream().filter(n -> n.path("subjectCode").asString().equals("BIO"))
                .findFirst().orElseThrow().path("id").asString();
        assertThat(api.put("/api/v1/academics/class-subjects/" + bio, Map.of("periodsPerWeek", 3, "doublePeriods", 2), token)
                .expect(422).body().path("code").asString()).isEqualTo("DOUBLE_PERIODS");
    }

    @Test
    void electivesAndCombinationsPerStudent() {
        api.post("/api/v1/academics/class-subjects/generate", Map.of("academicYearId", yearId), token).expect(201);
        String commerce = api.post("/api/v1/academics/class-subjects", Map.of("classId", classes.get("Form 1A"),
                "subjectId", subjects.get("COM"), "periodsPerWeek", 3), token).expect(201).data().path("id").asString();
        String kiswahili = classSubjects("Form 1A").findParents("subjectCode").stream()
                .filter(n -> n.path("subjectCode").asString().equals("KIS")).findFirst().orElseThrow().path("id").asString();

        String oLevel = admit("Form 1A", "Neema");
        JsonNode chosen = api.put("/api/v1/academics/enrollments/" + oLevel + "/electives", Map.of("classSubjectIds", List.of(commerce)),
                token).expect(200).data();
        assertThat(chosen.path("subjects").findParents("subjectCode").stream()
                .filter(n -> n.path("subjectCode").asString().equals("COM")).findFirst().orElseThrow()
                .path("selected").asBoolean()).isTrue();
        assertThat(api.put("/api/v1/academics/enrollments/" + oLevel + "/electives", Map.of("classSubjectIds", List.of(kiswahili)),
                token).expect(422).body().path("code").asString()).isEqualTo("ELECTIVE_COMPULSORY");
        assertThat(classSubjects("Form 1A").findParents("subjectCode").stream()
                .filter(n -> n.path("subjectCode").asString().equals("COM")).findFirst().orElseThrow()
                .path("electiveStudents").asLong()).isEqualTo(1);

        String pcm = api.get("/api/v1/academics/combinations", token).data().findParents("code").stream()
                .filter(n -> n.path("code").asString().equals("PCM")).findFirst().orElseThrow().path("id").asString();
        assertThat(api.put("/api/v1/academics/enrollments/" + oLevel + "/combination", Map.of("combinationId", pcm), token)
                .expect(422).body().path("code").asString()).isEqualTo("COMBINATION_LEVEL");
        String aLevel = admit("Form 5A", "Baraka");
        JsonNode withCombination = api.put("/api/v1/academics/enrollments/" + aLevel + "/combination", Map.of("combinationId", pcm),
                token).expect(200).data();
        assertThat(withCombination.path("combinationId").asString()).isEqualTo(pcm);
        api.post("/api/v1/academics/class-subjects/generate", Map.of("academicYearId", yearId, "classIds", List.of(classes.get("Form 5A"))),
                token).expect(201);
        assertThat(classSubjects("Form 5A").findValuesAsString("subjectCode")).containsExactlyInAnyOrder("PHY", "CHE", "AMA", "GS");
        JsonNode studentSubjects = api.get("/api/v1/academics/enrollments/" + aLevel + "/subjects", token).expect(200).data();
        assertThat(studentSubjects.path("subjects").findParents("subjectCode").stream()
                .allMatch(n -> n.path("selected").asBoolean())).isTrue();
        assertThat(api.get("/api/v1/students/" + api.get("/api/v1/students?q=baraka", token).body().path("content").get(0)
                .path("id").asString(), token).data().path("currentEnrollment").path("combinationId").asString()).isEqualTo(pcm);
    }

    @Test
    void teacherAssignmentsReplaceTheCurrentTeacherAndShowTheLoad() {
        api.post("/api/v1/academics/class-subjects/generate", Map.of("academicYearId", yearId), token).expect(201);
        String maths = classSubjects("Form 1A").findParents("subjectCode").stream()
                .filter(n -> n.path("subjectCode").asString().equals("BMA")).findFirst().orElseThrow().path("id").asString();
        String asha = api.createTeacher(token, "Asha", "Juma", 30);
        String paulo = api.createTeacher(token, "Paulo", "Lyimo", null);
        String clerk = api.post("/api/v1/hr/employees", Map.of("firstName", "Clerk", "lastName", "One"), token).expect(201)
                .data().path("id").asString();
        api.post("/api/v1/academics/teacher-assignments", Map.of("classSubjectId", maths, "employeeId", clerk), token)
                .expect(422);
        api.post("/api/v1/academics/teacher-assignments", Map.of("classSubjectId", maths, "employeeId", asha), token).expect(200);
        JsonNode replaced = api.post("/api/v1/academics/teacher-assignments", Map.of("classSubjectId", maths, "employeeId", paulo),
                token).expect(200).data();
        assertThat(replaced.findValuesAsString("teacherName")).containsExactly("Paulo Lyimo");
        assertThat(classSubjects("Form 1A").findParents("subjectCode").stream()
                .filter(n -> n.path("subjectCode").asString().equals("BMA")).findFirst().orElseThrow()
                .path("teacherName").asString()).isEqualTo("Paulo Lyimo");
        JsonNode loads = api.get("/api/v1/academics/teachers?academicYearId=" + yearId, token).expect(200).data();
        for (JsonNode load : loads) {
            if (load.path("fullName").asString().equals("Paulo Lyimo")) {
                assertThat(load.path("assignedPeriods").asInt()).isEqualTo(5);
            }
            if (load.path("fullName").asString().equals("Asha Juma")) {
                assertThat(load.path("assignedPeriods").asInt()).isZero();
            }
        }
        // teachers can look but not change
        String teacherToken = api.teacherLogin(token, paulo, "paulo." + school.code().toLowerCase());
        api.get("/api/v1/academics/subjects", teacherToken).expect(200);
        api.post("/api/v1/academics/teacher-assignments", Map.of("classSubjectId", maths, "employeeId", asha), teacherToken).expect(403);
    }

    @Test
    void academicCalendarItemsStayInsideTheYear() {
        String calendar = api.post("/api/v1/academics/calendars", Map.of("academicYearId", yearId, "name", "Kalenda 2027"), token)
                .expect(201).data().path("id").asString();
        api.post("/api/v1/academics/calendars/" + calendar + "/publish", null, token).expect(422);
        api.post("/api/v1/academics/calendars/" + calendar + "/items", Map.of("title", "Too early", "startDate", "2026-12-01",
                "activityType", "OPENING"), token).expect(422);
        JsonNode withItems = api.post("/api/v1/academics/calendars/" + calendar + "/items", Map.of("title", "Midterm break",
                "startDate", "2027-03-28", "endDate", "2027-04-04", "activityType", "MIDTERM_BREAK"), token).expect(201).data();
        assertThat(withItems.path("items")).hasSize(1);
        assertThat(api.post("/api/v1/academics/calendars/" + calendar + "/publish", null, token).expect(200).data()
                .path("status").asString()).isEqualTo("PUBLISHED");
        TestApi.OnboardedSchool other = api.onboardSchool("Musoma");
        api.post("/api/v1/academics/calendars/" + calendar + "/items", Map.of("title", "X", "startDate", "2027-03-01",
                "activityType", "OTHER"), other.adminToken()).expect(404);
    }
}
