package com.schoolmanagement.timetable.integration;

import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The whole timetable workflow: periods → class subjects and teachers → background generation → draft with no
 * clashes → manual edits with clash checks → PDF → publish → teacher absence with a free replacement.
 */
@IntegrationTest
class TimetableIntegrationTest {

    @Autowired
    TestApi api;

    @Test
    void generateEditPublishAndCoverAbsences() throws Exception {
        TestApi.OnboardedSchool school = api.onboardSchool("Tabora");
        String token = school.adminToken();
        api.awaitAcademicDefaults(token);
        String yearId = api.get("/api/v1/core/academic-years", token).data().get(0).path("id").asString();
        api.post("/api/v1/core/classes/generate", Map.of("academicYearId", yearId), token).expect(201);
        Map<String, String> classes = new HashMap<>();
        api.get("/api/v1/core/classes?academicYearId=" + yearId, token).data()
                .forEach(c -> classes.put(c.path("name").asString(), c.path("id").asString()));
        api.post("/api/v1/core/classrooms", Map.of("name", "Science Lab", "code", "LAB1", "roomType", "LAB"), token).expect(201);

        // nothing to schedule yet
        JsonNode periods = api.post("/api/v1/timetable/periods/defaults", null, token).expect(201).data();
        assertThat(periods.findParents("breakPeriod").stream().filter(p -> p.path("breakPeriod").asBoolean()).count()).isGreaterThanOrEqualTo(2);
        api.post("/api/v1/timetable/versions/generate", Map.of("academicYearId", yearId, "name", "Empty"), token).expect(422);

        // two Form 1 classes, 35 periods each, six teachers
        api.post("/api/v1/academics/class-subjects/generate", Map.of("academicYearId", yearId,
                "classIds", List.of(classes.get("Form 1A"), classes.get("Form 1B"))), token).expect(201);
        List<String> teachers = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            teachers.add(api.createTeacher(token, "Mwalimu" + i, "Test", 30));
        }
        int t = 0;
        int totalPeriods = 0;
        for (String cls : List.of("Form 1A", "Form 1B")) {
            for (JsonNode cs : api.get("/api/v1/academics/class-subjects?academicYearId=" + yearId + "&classId=" + classes.get(cls), token).data()) {
                api.post("/api/v1/academics/teacher-assignments", Map.of("classSubjectId", cs.path("id").asString(),
                        "employeeId", teachers.get(t++ % teachers.size())), token).expect(200);
                totalPeriods += cs.path("periodsPerWeek").asInt();
            }
        }
        assertThat(totalPeriods).isEqualTo(70);

        JsonNode job = api.post("/api/v1/timetable/versions/generate", Map.of("academicYearId", yearId, "name", "Draft 1",
                "timeLimitSeconds", 10), token).expect(202).data();
        assertThat(job.path("lessons").asInt()).isEqualTo(64); // 70 periods, three double practicals per class
        api.post("/api/v1/timetable/versions/generate", Map.of("academicYearId", yearId, "name", "Twice"), token).expect(422);
        String jobId = job.path("jobId").asString();
        long deadline = System.currentTimeMillis() + 90_000;
        while (!List.of("COMPLETED", "FAILED").contains(job.path("status").asString()) && System.currentTimeMillis() < deadline) {
            Thread.sleep(300);
            job = api.get("/api/v1/timetable/jobs/" + jobId, token).expect(200).data();
        }
        assertThat(job.path("status").asString()).as("job %s", job).isEqualTo("COMPLETED");
        assertThat(job.path("unassignedLessons").asInt()).isZero();
        String versionId = job.path("versionId").asString();
        JsonNode version = api.get("/api/v1/timetable/versions/" + versionId, token).expect(200).data();
        assertThat(version.path("status").asString()).isEqualTo("DRAFT");
        assertThat(version.path("entries").asInt()).isEqualTo(70);

        // the class grid has every period of its subjects, no class/teacher clash anywhere
        JsonNode grid = api.get("/api/v1/timetable/versions/" + versionId + "/grid?view=CLASS&targetId=" + classes.get("Form 1A"), token)
                .expect(200).data();
        assertThat(grid.path("cells")).hasSize(35);
        assertThat(grid.path("days")).hasSize(5);
        Set<String> teacherSlots = new HashSet<>();
        for (String cls : List.of("Form 1A", "Form 1B")) {
            JsonNode cells = api.get("/api/v1/timetable/versions/" + versionId + "/grid?view=CLASS&targetId=" + classes.get(cls), token)
                    .data().path("cells");
            Set<String> classSlots = new HashSet<>();
            for (JsonNode c : cells) {
                String slot = c.path("dayOfWeek").asInt() + "/" + c.path("periodId").asString();
                assertThat(classSlots.add(slot)).isTrue();
                assertThat(teacherSlots.add(c.path("teacherId").asString() + "/" + slot)).isTrue();
                if (c.path("subjectCode").asString().equals("BIO") && !c.path("roomName").isMissingNode()) {
                    assertThat(c.path("roomName").asString()).isEqualTo("Science Lab");
                }
            }
        }

        // manual edits are clash-checked
        JsonNode cells = grid.path("cells");
        JsonNode first = cells.get(0);
        JsonNode other = null;
        for (JsonNode c : cells) {
            if (c.path("dayOfWeek").asInt() != first.path("dayOfWeek").asInt() || !c.path("periodId").asString().equals(first.path("periodId").asString())) {
                other = c;
                break;
            }
        }
        JsonNode clash = api.put("/api/v1/timetable/entries/" + first.path("entryId").asString(), Map.of("dayOfWeek",
                other.path("dayOfWeek").asInt(), "periodId", other.path("periodId").asString()), token).expect(422).body();
        assertThat(clash.path("code").asString()).isEqualTo("TIMETABLE_CLASH");
        String breakId = periods.findParents("breakPeriod").stream().filter(p -> p.path("breakPeriod").asBoolean()).findFirst()
                .orElseThrow().path("id").asString();
        assertThat(api.put("/api/v1/timetable/entries/" + first.path("entryId").asString(), Map.of("dayOfWeek", 1, "periodId", breakId),
                token).expect(422).body().path("code").asString()).isEqualTo("PERIOD_IS_BREAK");
        api.delete("/api/v1/timetable/entries/" + first.path("entryId").asString(), token).expect(204);
        Map<String, Object> readd = Map.of("classId", classes.get("Form 1A"), "subjectId", first.path("subjectId").asString(),
                "teacherId", first.path("teacherId").asString(), "dayOfWeek", first.path("dayOfWeek").asInt(),
                "periodId", first.path("periodId").asString());
        api.post("/api/v1/timetable/versions/" + versionId + "/entries", readd, token).expect(201);
        api.post("/api/v1/timetable/versions/" + versionId + "/entries", readd, token).expect(422);

        // printable PDF
        var pdf = api.raw(MockMvcRequestBuilders.get("/api/v1/timetable/versions/" + versionId + "/pdf?view=TEACHER&targetId="
                + teachers.getFirst()), token).getResponse();
        assertThat(pdf.getStatus()).isEqualTo(200);
        assertThat(new String(pdf.getContentAsByteArray(), 0, 5)).isEqualTo("%PDF-");

        // publish; the published timetable can no longer be edited
        assertThat(api.post("/api/v1/timetable/versions/" + versionId + "/publish", null, token).expect(200).data()
                .path("status").asString()).isEqualTo("PUBLISHED");
        api.delete("/api/v1/timetable/entries/" + cells.get(1).path("entryId").asString(), token).expect(422);

        // a teacher is absent: cover with a teacher who is free at that time (not with a busy one)
        JsonNode lesson = cells.get(1);
        int day = lesson.path("dayOfWeek").asInt();
        LocalDate date = LocalDate.of(2027, 2, 1).with(TemporalAdjusters.nextOrSame(DayOfWeek.of(day)));
        Set<String> busyThen = new HashSet<>();
        for (String teacher : teachers) {
            JsonNode theirs = api.get("/api/v1/timetable/versions/" + versionId + "/grid?view=TEACHER&targetId=" + teacher, token).data();
            for (JsonNode c : theirs.path("cells")) {
                if (c.path("dayOfWeek").asInt() == day && c.path("periodId").asString().equals(lesson.path("periodId").asString())) {
                    busyThen.add(teacher);
                }
            }
        }
        String busy = busyThen.stream().filter(id -> !id.equals(lesson.path("teacherId").asString())).findFirst().orElse(null);
        String free = teachers.stream().filter(id -> !busyThen.contains(id)).findFirst().orElseThrow();
        String entryId = lesson.path("entryId").asString();
        if (busy != null) {
            assertThat(api.post("/api/v1/timetable/entries/" + entryId + "/exceptions", Map.of("date", date.toString(),
                    "replacementTeacherId", busy), token).expect(422).body().path("code").asString()).isEqualTo("REPLACEMENT_BUSY");
        }
        api.post("/api/v1/timetable/entries/" + entryId + "/exceptions", Map.of("date", date.plusDays(1).toString(),
                "replacementTeacherId", free), token).expect(422);
        JsonNode cover = api.post("/api/v1/timetable/entries/" + entryId + "/exceptions", Map.of("date", date.toString(),
                "reason", "Sick leave", "replacementTeacherId", free), token).expect(201).data();
        assertThat(cover.path("replacementTeacherId").asString()).isEqualTo(free);
        assertThat(api.get("/api/v1/timetable/exceptions?date=" + date, token).data()).hasSize(1);

        // the teacher sees their own published timetable
        String teacherToken = api.teacherLogin(token, teachers.getFirst(), "mwalimu0." + school.code().toLowerCase());
        JsonNode mine = api.get("/api/v1/timetable/my", teacherToken).expect(200).data();
        assertThat(mine.path("view").asString()).isEqualTo("TEACHER");
        assertThat(mine.path("cells").size()).isGreaterThan(0);
        api.post("/api/v1/timetable/versions/generate", Map.of("academicYearId", yearId, "name", "No"), teacherToken).expect(403);

        // other schools cannot see it
        TestApi.OnboardedSchool otherSchool = api.onboardSchool("Kahama");
        api.get("/api/v1/timetable/versions/" + versionId, otherSchool.adminToken()).expect(404);
        api.get("/api/v1/timetable/jobs/" + jobId, otherSchool.adminToken()).expect(404);
        assertThat(LocalTime.parse(periods.get(0).path("startTime").asString())).isEqualTo(LocalTime.of(7, 30));
    }
}
