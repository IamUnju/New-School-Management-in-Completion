package com.schoolmanagement.hr.integration;

import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class HrIntegrationTest {

    @Autowired
    TestApi api;

    @Test
    void employeesTeachersLoginsAndClassTeachers() {
        TestApi.OnboardedSchool school = api.onboardSchool("Songea");
        String token = school.adminToken();
        api.post("/api/v1/hr/departments/defaults", null, token).expect(200);
        String academic = api.get("/api/v1/hr/departments", token).data().findValues("id").stream()
                .filter(n -> true).findFirst().orElseThrow().asString();
        String position = api.post("/api/v1/hr/positions", Map.of("name", "Subject Teacher", "departmentId", academic), token)
                .expect(201).data().path("id").asString();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("firstName", "Agnes");
        body.put("lastName", "Mrema");
        body.put("phone", "0713 555 111");
        body.put("email", "Agnes@Example.com");
        body.put("departmentId", academic);
        body.put("positionId", position);
        body.put("teacher", Map.of("registrationNumber", "TSC-1001", "specialization", "Mathematics", "maxPeriodsPerWeek", 30));
        JsonNode agnes = api.post("/api/v1/hr/employees", body, token).expect(201).data();
        assertThat(agnes.path("employeeNumber").asString()).isEqualTo(school.code() + "/EMP/0001");
        assertThat(agnes.path("phone").asString()).isEqualTo("+255713555111");
        assertThat(agnes.path("email").asString()).isEqualTo("agnes@example.com");
        assertThat(agnes.path("teacher").path("maxPeriodsPerWeek").asInt()).isEqualTo(30);
        assertThat(agnes.path("positionName").asString()).isEqualTo("Subject Teacher");

        String clerk = api.post("/api/v1/hr/employees", Map.of("firstName", "Juma", "lastName", "Ally"), token)
                .expect(201).data().path("id").asString();
        assertThat(api.get("/api/v1/hr/employees?teachersOnly=true", token).body().path("totalElements").asLong()).isEqualTo(1);
        assertThat(api.get("/api/v1/hr/employees?q=0713555111", token).body().path("totalElements").asLong()).isEqualTo(1);

        // login with the Teacher role
        String agnesId = agnes.path("id").asString();
        String teacherToken = api.teacherLogin(token, agnesId, "agnes.mrema." + school.code().toLowerCase());
        assertThat(api.get("/api/v1/hr/employees/" + agnesId, token).data().path("hasLogin").asBoolean()).isTrue();
        api.get("/api/v1/hr/employees", teacherToken).expect(403);

        // class teacher: must be an active employee of this school
        String yearId = api.get("/api/v1/core/academic-years", token).data().get(0).path("id").asString();
        api.post("/api/v1/core/classes/generate", Map.of("academicYearId", yearId), token).expect(201);
        JsonNode form1a = null;
        for (JsonNode c : api.get("/api/v1/core/classes?academicYearId=" + yearId, token).data()) {
            if (c.path("name").asString().equals("Form 1A")) {
                form1a = c;
            }
        }
        String classId = form1a.path("id").asString();
        JsonNode updated = api.put("/api/v1/core/classes/" + classId, Map.of("name", "Form 1A", "classTeacherId", agnesId, "active", true),
                token).expect(200).data();
        assertThat(updated.path("classTeacherName").asString()).isEqualTo("Agnes Mrema");
        api.post("/api/v1/hr/employees/" + clerk + "/status", Map.of("status", "TERMINATED"), token).expect(200);
        assertThat(api.put("/api/v1/core/classes/" + classId, Map.of("name", "Form 1A", "classTeacherId", clerk, "active", true), token)
                .expect(422).body().path("code").asString()).isEqualTo("TEACHER_INACTIVE");

        // another school can neither see the employee nor use them as class teacher
        TestApi.OnboardedSchool other = api.onboardSchool("Mpanda");
        api.get("/api/v1/hr/employees/" + agnesId, other.adminToken()).expect(404);
        String otherYear = api.get("/api/v1/core/academic-years", other.adminToken()).data().get(0).path("id").asString();
        api.post("/api/v1/core/classes/generate", Map.of("academicYearId", otherYear), other.adminToken()).expect(201);
        String otherClass = api.get("/api/v1/core/classes?academicYearId=" + otherYear, other.adminToken()).data().get(0)
                .path("id").asString();
        api.put("/api/v1/core/classes/" + otherClass, Map.of("name", "X", "classTeacherId", agnesId, "active", true),
                other.adminToken()).expect(404);
    }
}
