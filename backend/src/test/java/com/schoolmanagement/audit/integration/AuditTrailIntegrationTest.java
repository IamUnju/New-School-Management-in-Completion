package com.schoolmanagement.audit.integration;

import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class AuditTrailIntegrationTest {

    @Autowired
    TestApi api;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void entityChangesAreRecordedWithOldAndNewValuesAndActor() {
        TestApi.OnboardedSchool school = api.onboardSchool("Lindi");
        String token = school.adminToken();
        String adminId = api.get("/api/v1/account/me", token).data().path("userId").asString();

        String streamId = api.post("/api/v1/core/streams", Map.of("name", "Green"), token).expect(201).data().path("id").asString();
        api.put("/api/v1/core/streams/" + streamId, Map.of("name", "Emerald", "code", "GREEN"), token).expect(200);

        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT l.action, l.user_id, l.module_name, c.old_values::text AS old_values, c.new_values::text AS new_values
                FROM audit.activity_logs l LEFT JOIN audit.record_changes c ON c.log_id = l.log_id
                WHERE l.entity_type = 'Stream' AND l.entity_id = ? ORDER BY l.created_at
                """, UUID.fromString(streamId));
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).get("action")).isEqualTo("CREATE");
        assertThat(rows.get(0).get("module_name")).isEqualTo("core");
        assertThat(rows.get(0).get("user_id").toString()).isEqualTo(adminId);
        assertThat((String) rows.get(0).get("new_values")).contains("\"name\": \"Green\"");
        assertThat(rows.get(1).get("action")).isEqualTo("UPDATE");
        assertThat((String) rows.get(1).get("old_values")).contains("Green").doesNotContain("code");
        assertThat((String) rows.get(1).get("new_values")).contains("Emerald");

        // through the API
        JsonNode page = api.get("/api/v1/audit/activity-logs?entityType=Stream&entityId=" + streamId, token).expect(200).body();
        assertThat(page.path("totalElements").asLong()).isEqualTo(2);
        assertThat(page.path("content").get(0).path("action").asString()).isEqualTo("UPDATE");
    }

    @Test
    void passwordHashesNeverReachTheAuditTrail() {
        TestApi.OnboardedSchool school = api.onboardSchool("Mtwara");
        String userId = api.createUser(school.adminToken(), "audit.user" + System.nanoTime(), "Siri2026pass", null, "Teacher");
        api.post("/api/v1/identity/users/" + userId + "/reset-password", Map.of("newPassword", "Siri2027pass"), school.adminToken())
                .expect(200);
        List<String> values = jdbc.queryForList("""
                SELECT coalesce(c.old_values::text, '') || coalesce(c.new_values::text, '')
                FROM audit.activity_logs l JOIN audit.record_changes c ON c.log_id = l.log_id
                WHERE l.entity_id = ?
                """, String.class, UUID.fromString(userId));
        assertThat(values).isNotEmpty().allSatisfy(v -> assertThat(v).doesNotContain("passwordHash").doesNotContain("bcrypt"));
        Long resets = jdbc.queryForObject("SELECT count(*) FROM audit.activity_logs WHERE entity_id = ? AND action = 'PASSWORD_RESET'",
                Long.class, UUID.fromString(userId));
        assertThat(resets).isEqualTo(1);
    }

    @Test
    void signInsAndFailuresAreRecordedAndRoleChangesAreAudited() {
        TestApi.OnboardedSchool school = api.onboardSchool("Kigoma");
        String username = "audited." + System.nanoTime();
        String userId = api.createUser(school.adminToken(), username, "Ingia2026x", null, "Teacher");
        api.post("/api/v1/auth/login", Map.of("identifier", username, "password", "wrong"), null).expect(401);
        api.login(username, "Ingia2026x");
        api.put("/api/v1/identity/users/" + userId + "/roles",
                Map.of("roleIds", List.of(api.roleId(school.adminToken(), "Head Teacher"))), school.adminToken()).expect(200);

        List<String> actions = jdbc.queryForList("SELECT action || ':' || coalesce(entity_type, '') FROM audit.activity_logs "
                + "WHERE entity_id = ? ORDER BY created_at", String.class, UUID.fromString(userId));
        assertThat(actions).contains("LOGIN_FAILED:User", "LOGIN:User", "UPDATE:UserRoles");
        String roleChange = jdbc.queryForObject("""
                SELECT c.new_values::text FROM audit.activity_logs l JOIN audit.record_changes c ON c.log_id = l.log_id
                WHERE l.entity_id = ? AND l.entity_type = 'UserRoles'
                """, String.class, UUID.fromString(userId));
        assertThat(roleChange).contains("Head Teacher");
    }

    @Test
    void auditLogRequiresPermission() {
        TestApi.OnboardedSchool school = api.onboardSchool("Rukwa");
        String username = "noaudit." + System.nanoTime();
        api.createUser(school.adminToken(), username, "Hapana2026", null, "Teacher");
        api.get("/api/v1/audit/activity-logs", api.token(username, "Hapana2026")).expect(403);
    }
}
