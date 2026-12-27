package com.schoolmanagement.core.integration;

import com.schoolmanagement.core.events.SchoolRegisteredEvent;
import com.schoolmanagement.identity.DefaultRole;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@RecordApplicationEvents
class SchoolOnboardingIntegrationTest {

    @Autowired
    TestApi api;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ApplicationEvents events;

    @Test
    void onboardingCreatesTheWholeSchoolStructureAndAdministrator() {
        TestApi.OnboardedSchool school = api.onboardSchool("Kilimanjaro");

        // Tanzanian structure: 4 education levels, 15 grade levels in promotion order
        JsonNode levels = api.get("/api/v1/core/education-levels", school.adminToken()).expect(200).data();
        assertThat(levels).hasSize(4);
        List<String> grades = new ArrayList<>();
        levels.forEach(level -> level.path("gradeLevels").forEach(g -> grades.add(g.path("code").asString())));
        assertThat(grades).containsExactly("BABY", "MIDDLE", "STD1", "STD2", "STD3", "STD4", "STD5", "STD6", "STD7",
                "F1", "F2", "F3", "F4", "F5", "F6");

        // first academic year is current, with two terms
        JsonNode years = api.get("/api/v1/core/academic-years", school.adminToken()).expect(200).data();
        assertThat(years).hasSize(1);
        assertThat(years.get(0).path("current").asBoolean()).isTrue();
        assertThat(years.get(0).path("terms")).hasSize(2);

        // streams, settings, default roles
        assertThat(api.get("/api/v1/core/streams", school.adminToken()).expect(200).data()).hasSize(2);
        assertThat(api.get("/api/v1/core/school/settings", school.adminToken()).expect(200).data().size()).isGreaterThanOrEqualTo(5);
        List<String> roles = new ArrayList<>();
        api.get("/api/v1/identity/roles", school.adminToken()).expect(200).data()
                .forEach(role -> roles.add(role.path("name").asString()));
        assertThat(roles).containsExactlyInAnyOrderElementsOf(Arrays.stream(DefaultRole.values()).map(DefaultRole::roleName).toList());

        // administrator signs in with school-level permissions but no platform permissions
        JsonNode me = api.get("/api/v1/account/me", school.adminToken()).expect(200).data();
        assertThat(me.path("schoolId").asString()).isEqualTo(school.schoolId().toString());
        assertThat(me.path("schoolName").asString()).startsWith("Kilimanjaro School");
        List<String> permissions = new ArrayList<>();
        me.path("permissions").forEach(p -> permissions.add(p.asString()));
        assertThat(permissions).contains("IDENTITY_USER_MANAGE", "CORE_ACADEMIC_STRUCTURE_MANAGE", "FINANCE_PAYMENT_REVERSE")
                .doesNotContain("SYSTEM_ADMINISTRATION", "PORTAL_PARENT_ACCESS");
        assertThat(me.path("superAdministrator").asBoolean()).isFalse();

        // event for other modules
        assertThat(events.stream(SchoolRegisteredEvent.class))
                .anyMatch(e -> e.schoolId().equals(school.schoolId()) && e.educationLevelCodes().size() == 4);

        // audited, attributed to the new school
        Long audited = jdbc.queryForObject("SELECT count(*) FROM audit.activity_logs WHERE school_id = ? AND action = 'CREATE'",
                Long.class, school.schoolId());
        assertThat(audited).isGreaterThan(20);
    }

    @Test
    void schoolCodesAreUnique() {
        TestApi.OnboardedSchool first = api.onboardSchool("Arusha");
        Map<String, Object> duplicate = TestApi.onboardingRequest(first.code(), "Another", "admin.other" + UUID.randomUUID().toString().substring(0, 6));
        api.post("/api/v1/platform/schools", duplicate, api.superAdminToken()).expect(422);
    }

    @Test
    void onlySuperAdministratorsCanOnboard() {
        TestApi.OnboardedSchool school = api.onboardSchool("Mbeya");
        Map<String, Object> request = TestApi.onboardingRequest("ZZ" + System.nanoTime() % 100000, "Rogue", "admin.rogue1");
        api.post("/api/v1/platform/schools", request, school.adminToken()).expect(403);
        api.post("/api/v1/platform/schools", request, null).expect(401);
    }

    @Test
    void suspendedSchoolCannotSignIn() {
        TestApi.OnboardedSchool school = api.onboardSchool("Tabora");
        api.post("/api/v1/platform/schools/" + school.schoolId() + "/suspend", null, api.superAdminToken()).expect(200);
        api.post("/api/v1/auth/login", Map.of("identifier", school.adminUsername(), "password", TestApi.ADMIN_PASSWORD), null)
                .expect(401);
        api.post("/api/v1/platform/schools/" + school.schoolId() + "/reactivate", null, api.superAdminToken()).expect(200);
        api.token(school.adminUsername(), TestApi.ADMIN_PASSWORD);
    }

    @Test
    void defaultRolePermissionsAllExistInTheCatalogue() {
        List<String> known = jdbc.queryForList("SELECT permission_code FROM identity.permissions", String.class);
        for (DefaultRole role : DefaultRole.values()) {
            assertThat(known).as(role.name()).containsAll(role.permissions());
        }
    }
}
