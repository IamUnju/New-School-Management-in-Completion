package com.schoolmanagement.identity.integration;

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
class UserAndRoleManagementIntegrationTest {

    @Autowired
    TestApi api;

    TestApi.OnboardedSchool school;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Tanga");
    }

    @Test
    void createSearchUpdateAndDeactivateUsers() {
        String admin = school.adminToken();
        String username = "Juma.Teacher" + System.nanoTime();
        String id = api.createUser(admin, username, "Mwalimu2026", "0713 222 333", "Teacher");

        JsonNode user = api.get("/api/v1/identity/users/" + id, admin).expect(200).data();
        assertThat(user.path("username").asString()).isEqualTo(username.toLowerCase());
        assertThat(user.path("phone").asString()).isEqualTo("+255713222333");

        JsonNode found = api.get("/api/v1/identity/users?q=juma.teacher", admin).expect(200).body();
        assertThat(found.path("content").findValuesAsString("id")).contains(id);

        api.put("/api/v1/identity/users/" + id, Map.of("firstName", "Juma", "lastName", "Hamisi",
                "email", "juma" + System.nanoTime() + "@shule.tz"), admin).expect(200);

        // duplicate username
        api.post("/api/v1/identity/users", Map.of("username", username, "firstName", "x", "lastName", "y",
                "password", "Another2026", "roleIds", List.of(api.roleId(admin, "Teacher"))), admin).expect(422);

        api.post("/api/v1/identity/users/" + id + "/deactivate", null, admin).expect(200);
        api.post("/api/v1/auth/login", Map.of("identifier", username, "password", "Mwalimu2026"), null).expect(401);
        api.post("/api/v1/identity/users/" + id + "/activate", null, admin).expect(200);
        api.login(username, "Mwalimu2026");

        api.post("/api/v1/identity/users/" + id + "/reset-password", Map.of("newPassword", "Reset2026pw"), admin).expect(200);
        api.login(username, "Reset2026pw");
    }

    @Test
    void permissionsDecideAccessNotRoleNames() {
        String admin = school.adminToken();
        String username = "librarian." + System.nanoTime();
        api.createUser(admin, username, "Maktaba2026", null, "Librarian");
        String librarian = api.token(username, "Maktaba2026");
        api.get("/api/v1/identity/users", librarian).expect(403);

        // rename the role and grant a permission: access follows the permission
        String roleId = api.roleId(admin, "Librarian");
        api.put("/api/v1/identity/roles/" + roleId, Map.of("name", "Maktaba", "permissionCodes",
                List.of("LIBRARY_MANAGE", "IDENTITY_USER_VIEW")), admin).expect(200);
        String refreshed = api.token(username, "Maktaba2026");
        api.get("/api/v1/identity/users", refreshed).expect(200);
    }

    @Test
    void noPrivilegeEscalation() {
        String admin = school.adminToken();

        // platform permissions can never be granted to a school role, even by the school administrator
        JsonNode platform = api.post("/api/v1/identity/roles", Map.of("name", "Sneaky",
                "permissionCodes", List.of("SYSTEM_ADMINISTRATION")), admin).expect(422).body();
        assertThat(platform.path("code").asString()).isEqualTo("PLATFORM_PERMISSION");

        // a user manager without finance permissions cannot hand out the Accountant role
        api.post("/api/v1/identity/roles", Map.of("name", "User Manager",
                "permissionCodes", List.of("IDENTITY_USER_MANAGE", "IDENTITY_USER_VIEW", "IDENTITY_ROLE_VIEW")), admin).expect(201);
        String managerName = "manager." + System.nanoTime();
        String managerId = api.createUser(admin, managerName, "Meneja2026x", null, "User Manager");
        String manager = api.token(managerName, "Meneja2026x");

        JsonNode escalation = api.post("/api/v1/identity/users", Map.of("username", "acc." + System.nanoTime(),
                "firstName", "a", "lastName", "b", "password", "Hesabu2026x",
                "roleIds", List.of(api.roleId(admin, "Accountant"))), manager).expect(422).body();
        assertThat(escalation.path("code").asString()).isEqualTo("PERMISSION_NOT_HELD");

        // nobody changes their own roles or deactivates themselves
        api.put("/api/v1/identity/users/" + managerId + "/roles",
                Map.of("roleIds", List.of(api.roleId(admin, "School Administrator"))), manager).expect(422);
        api.post("/api/v1/identity/users/" + managerId + "/deactivate", null, manager).expect(422);
    }

    @Test
    void rolesInUseCannotBeDeleted() {
        String admin = school.adminToken();
        String roleId = api.post("/api/v1/identity/roles", Map.of("name", "Nurse",
                "description", "School nurse", "permissionCodes", List.of("STUDENT_VIEW", "STUDENT_MEDICAL_VIEW")), admin)
                .expect(201).data().path("id").asString();
        String userId = api.createUser(admin, "nurse." + System.nanoTime(), "Muuguzi2026", null, "Nurse");
        api.delete("/api/v1/identity/roles/" + roleId, admin).expect(422);
        api.put("/api/v1/identity/users/" + userId + "/roles", Map.of("roleIds", List.of(api.roleId(admin, "Teacher"))), admin)
                .expect(200);
        api.delete("/api/v1/identity/roles/" + roleId, admin).expect(204);
    }

    @Test
    void permissionCatalogueIsGroupedByModule() {
        JsonNode permissions = api.get("/api/v1/identity/permissions", school.adminToken()).expect(200).data();
        assertThat(permissions.size()).isGreaterThan(60);
        assertThat(permissions.findValuesAsString("moduleName")).contains("core", "identity", "finance", "platform");
    }
}
