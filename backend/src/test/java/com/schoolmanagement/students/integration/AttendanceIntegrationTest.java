package com.schoolmanagement.students.integration;

import com.schoolmanagement.students.events.StudentAbsentEvent;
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
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@RecordApplicationEvents
class AttendanceIntegrationTest {

    @Autowired
    TestApi api;

    @Autowired
    ApplicationEvents events;

    TestApi.OnboardedSchool school;
    String classId;
    String otherClassId;
    String neema;
    String baraka;
    String asha;
    LocalDate today = LocalDate.now(ZoneId.of("Africa/Dar_es_Salaam"));

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Mbeya");
        StudentFixtures fx = new StudentFixtures(api, school.adminToken());
        Map<String, String> classes = fx.generateClasses(fx.yearAroundToday("Attendance year"));
        classId = classes.get("Form 1A");
        otherClassId = classes.get("Form 1B");
        neema = fx.admit(classId, "Neema", "Mushi").path("id").asString();
        baraka = fx.admit(classId, "Baraka", "Lyimo").path("id").asString();
        asha = fx.admit(otherClassId, "Asha", "Juma").path("id").asString();
    }

    private Map<String, Object> register(LocalDate date, List<Map<String, Object>> entries) {
        return Map.of("classId", classId, "date", date.toString(), "entries", entries);
    }

    private static Map<String, Object> mark(String studentId, String status) {
        return Map.of("studentId", studentId, "status", status);
    }

    private long absentEvents() {
        return events.stream(StudentAbsentEvent.class).filter(e -> e.schoolId().equals(school.schoolId())).count();
    }

    @Test
    void teacherTakesTheRegisterAndAbsenceIsPublishedOnce() {
        // only the class teacher (or someone who manages students) may take the register
        String classTeacher = api.createTeacher(school.adminToken(), "Rehema", "Mushi", null);
        String token = api.teacherLogin(school.adminToken(), classTeacher, "teacher." + school.code().toLowerCase());
        String otherTeacher = api.createTeacher(school.adminToken(), "Paulo", "Lyimo", null);
        String otherToken = api.teacherLogin(school.adminToken(), otherTeacher, "other." + school.code().toLowerCase());
        api.put("/api/v1/core/classes/" + classId, Map.of("name", "Form 1A", "classTeacherId", classTeacher, "active", true),
                school.adminToken()).expect(200);
        assertThat(api.get("/api/v1/students/attendance/register?classId=" + classId, otherToken).expect(200).data()
                .path("canTake").asBoolean()).isFalse();
        assertThat(api.post("/api/v1/students/attendance/register", register(today, List.of(mark(neema, "PRESENT"))), otherToken)
                .expect(422).body().path("code").asString()).isEqualTo("NOT_CLASS_TEACHER");

        JsonNode empty = api.get("/api/v1/students/attendance/register?classId=" + classId, token).expect(200).data();
        assertThat(empty.path("taken").asBoolean()).isFalse();
        assertThat(empty.path("canTake").asBoolean()).isTrue();
        assertThat(empty.path("entries")).hasSize(2);
        assertThat(empty.path("counts").path("unmarked").asInt()).isEqualTo(2);

        JsonNode saved = api.post("/api/v1/students/attendance/register",
                register(today, List.of(mark(neema, "PRESENT"), mark(baraka, "ABSENT"))), token).expect(200).data();
        assertThat(saved.path("taken").asBoolean()).isTrue();
        assertThat(saved.path("counts").path("present").asInt()).isEqualTo(1);
        assertThat(saved.path("counts").path("absent").asInt()).isEqualTo(1);
        assertThat(absentEvents()).isEqualTo(1);

        // saving the same register again does not notify twice; correcting to PRESENT neither
        api.post("/api/v1/students/attendance/register",
                register(today, List.of(mark(neema, "PRESENT"), mark(baraka, "ABSENT"))), token).expect(200);
        assertThat(absentEvents()).isEqualTo(1);
        JsonNode corrected = api.post("/api/v1/students/attendance/register",
                register(today, List.of(mark(baraka, "LATE"))), token).expect(200).data();
        assertThat(corrected.path("counts").path("late").asInt()).isEqualTo(1);
        assertThat(corrected.path("counts").path("absent").asInt()).isZero();
        assertThat(absentEvents()).isEqualTo(1);

        JsonNode history = api.get("/api/v1/students/" + baraka + "/attendance?from=" + today.minusDays(7), token)
                .expect(200).data();
        assertThat(history.path("late").asInt()).isEqualTo(1);
        assertThat(history.path("attendanceRate").asDouble()).isEqualTo(100.0);
        assertThat(history.path("days").get(0).path("className").asString()).isEqualTo("Form 1A");
    }

    @Test
    void registerIsValidated() {
        String token = school.adminToken();
        JsonNode future = api.post("/api/v1/students/attendance/register",
                register(today.plusDays(1), List.of(mark(neema, "PRESENT"))), token).expect(422).body();
        assertThat(future.path("code").asString()).isEqualTo("ATTENDANCE_FUTURE");
        JsonNode outsideYear = api.post("/api/v1/students/attendance/register",
                register(today.minusDays(400), List.of(mark(neema, "PRESENT"))), token).expect(422).body();
        assertThat(outsideYear.path("code").asString()).isEqualTo("ATTENDANCE_OUTSIDE_YEAR");
        JsonNode stranger = api.post("/api/v1/students/attendance/register",
                register(today, List.of(mark(asha, "PRESENT"))), token).expect(422).body();
        assertThat(stranger.path("code").asString()).isEqualTo("STUDENT_NOT_IN_CLASS");
        api.post("/api/v1/students/attendance/register",
                register(today, List.of(mark(neema, "PRESENT"), mark(neema, "ABSENT"))), token).expect(422);
        api.post("/api/v1/students/attendance/register", Map.of("classId", classId, "date", today.toString(),
                "entries", List.of()), token).expect(400);
    }

    @Test
    void accountantCannotTakeAttendance() {
        String user = "acc." + school.code().toLowerCase();
        api.createUser(school.adminToken(), user, "Mhasibu2026", null, "Accountant");
        String token = api.token(user, "Mhasibu2026");
        api.get("/api/v1/students/attendance/register?classId=" + classId, token).expect(403);
        api.post("/api/v1/students/attendance/register", register(today, List.of(mark(neema, "PRESENT"))), token).expect(403);
    }
}
