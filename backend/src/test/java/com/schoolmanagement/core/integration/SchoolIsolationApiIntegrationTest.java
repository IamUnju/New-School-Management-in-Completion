package com.schoolmanagement.core.integration;

import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Through the real API: a school can neither read nor change another school's data. */
@IntegrationTest
class SchoolIsolationApiIntegrationTest {

    @Autowired
    TestApi api;

    @Test
    void schoolsAreIsolated() {
        TestApi.OnboardedSchool a = api.onboardSchool("Morogoro");
        TestApi.OnboardedSchool b = api.onboardSchool("Iringa");

        String streamOfB = api.get("/api/v1/core/streams", b.adminToken()).data().get(0).path("id").asString();
        String yearOfB = api.get("/api/v1/core/academic-years", b.adminToken()).data().get(0).path("id").asString();
        String bTeacher = api.createUser(b.adminToken(), "teacher.b" + System.nanoTime(), "Mwalimu2026", null, "Teacher");

        // lists show only own data
        JsonNode usersOfA = api.get("/api/v1/identity/users?size=200", a.adminToken()).expect(200).body();
        assertThat(usersOfA.path("content").findValuesAsString("id")).doesNotContain(bTeacher);
        assertThat(api.get("/api/v1/core/streams", a.adminToken()).data().findValuesAsString("id")).doesNotContain(streamOfB);

        // direct access by id is "not found"
        api.get("/api/v1/identity/users/" + bTeacher, a.adminToken()).expect(404);
        api.put("/api/v1/core/streams/" + streamOfB, Map.of("name", "Hacked"), a.adminToken()).expect(404);
        api.post("/api/v1/core/academic-years/" + yearOfB + "/close", null, a.adminToken()).expect(404);
        api.post("/api/v1/identity/users/" + bTeacher + "/deactivate", null, a.adminToken()).expect(404);
        api.post("/api/v1/core/classes", Map.of("academicYearId", yearOfB,
                "gradeLevelId", api.get("/api/v1/core/education-levels", b.adminToken()).data().get(0)
                        .path("gradeLevels").get(0).path("id").asString()), a.adminToken()).expect(404);

        // B's school is untouched
        assertThat(api.get("/api/v1/core/streams", b.adminToken()).data().get(0).path("name").asString()).isNotEqualTo("Hacked");

        // a school user cannot switch school; a Super Administrator can
        api.get("/api/v1/core/streams", a.adminToken(), b.schoolId().toString()).expect(403);
        JsonNode asSuper = api.get("/api/v1/core/streams", api.superAdminToken(), b.schoolId().toString()).expect(200).data();
        assertThat(asSuper.findValuesAsString("id")).contains(streamOfB);

        // a Super Administrator without a selected school sees no school data
        api.get("/api/v1/core/streams", api.superAdminToken()).expect(200);
        assertThat(api.get("/api/v1/core/streams", api.superAdminToken()).data()).isEmpty();
    }
}
