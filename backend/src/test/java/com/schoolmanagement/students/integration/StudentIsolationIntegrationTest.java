package com.schoolmanagement.students.integration;

import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** One school can never read or change another school's students, guardians or registers. */
@IntegrationTest
class StudentIsolationIntegrationTest {

    @Autowired
    TestApi api;

    @Test
    void schoolsCannotSeeOrChangeEachOthersStudents() {
        TestApi.OnboardedSchool a = api.onboardSchool("Lindi");
        TestApi.OnboardedSchool b = api.onboardSchool("Mtwara");
        StudentFixtures fxA = new StudentFixtures(api, a.adminToken());
        StudentFixtures fxB = new StudentFixtures(api, b.adminToken());
        Map<String, String> classesA = fxA.generateClasses(fxA.yearAroundToday("Year A"));
        Map<String, String> classesB = fxB.generateClasses(fxB.currentYearId());
        JsonNode studentA = fxA.admit(classesA.get("Form 1A"), "Neema", "Mushi");
        String idA = studentA.path("id").asString();
        String guardianA = studentA.path("guardians").get(0).path("guardianId").asString();
        String idB = fxB.admit(classesB.get("Form 1A"), "Baraka", "Lyimo").path("id").asString();
        String tokenB = b.adminToken();

        api.get("/api/v1/students/" + idA, tokenB).expect(404);
        api.get("/api/v1/students/" + idA + "/enrollments", tokenB).expect(404);
        api.get("/api/v1/students/" + idA + "/documents", tokenB).expect(404);
        api.put("/api/v1/students/" + idA + "/address", Map.of("region", "Hacked"), tokenB).expect(404);
        api.post("/api/v1/students/" + idA + "/medical-records", Map.of("recordType", "OTHER", "description", "x"), tokenB)
                .expect(404);
        api.get("/api/v1/students/guardians/" + guardianA, tokenB).expect(404);
        // B cannot link A's guardian to its own student, nor admit into A's class
        api.post("/api/v1/students/" + idB + "/guardians", Map.of("guardianId", guardianA, "relationship", "FATHER"), tokenB)
                .expect(404);
        api.post("/api/v1/students", StudentFixtures.admission(classesA.get("Form 1A"), "X", "Y",
                List.of(StudentFixtures.guardian("C", "D", TestApi.randomPhone()[0], "FATHER", true))), tokenB).expect(404);
        api.post("/api/v1/students/" + idB + "/transfers", Map.of("toClassId", classesA.get("Form 1B")), tokenB).expect(404);
        // nor read or write A's class register
        String today = LocalDate.now(ZoneId.of("Africa/Dar_es_Salaam")).toString();
        api.get("/api/v1/students/attendance/register?classId=" + classesA.get("Form 1A"), tokenB).expect(404);
        api.post("/api/v1/students/attendance/register", Map.of("classId", classesA.get("Form 1A"), "date", today,
                "entries", List.of(Map.of("studentId", idA, "status", "ABSENT"))), tokenB).expect(404);

        JsonNode listB = api.get("/api/v1/students?q=neema", tokenB).expect(200).body();
        assertThat(listB.path("totalElements").asLong()).isZero();
        assertThat(api.get("/api/v1/students/guardians", tokenB).body().path("totalElements").asLong()).isEqualTo(1);
        // A's data is untouched
        assertThat(api.get("/api/v1/students/" + idA, a.adminToken()).expect(200).data().path("address").path("region")
                .asString()).isEqualTo("Arusha");
    }
}
