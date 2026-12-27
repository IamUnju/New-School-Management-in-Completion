package com.schoolmanagement.hr.integration;

import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.schoolmanagement.support.FeeFixtures.await;
import static org.assertj.core.api.Assertions.assertThat;

/** Contracts, qualifications, documents, staff attendance and leave (self-service, balances, approval rules). */
@IntegrationTest
class HrRecordsIntegrationTest {

    @Autowired
    TestApi api;

    TestApi.OnboardedSchool school;
    String admin;
    String hrOfficer;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Staff");
        admin = school.adminToken();
        String name = "hr" + school.code().toLowerCase();
        api.createUser(admin, name, "Utumishi2026x", null, "HR Officer");
        hrOfficer = api.token(name, "Utumishi2026x");
    }

    @Test
    void contractsQualificationsAndDocuments() {
        String teacher = api.createTeacher(admin, "Rehema", "Nyerere", 30);
        api.post("/api/v1/hr/employees/" + teacher + "/contracts", Map.of("type", "CONTRACT", "startDate", "2027-01-01",
                "basicSalary", 900000), hrOfficer).expect(422); // fixed term needs an end date
        String first = api.post("/api/v1/hr/employees/" + teacher + "/contracts", Map.of("type", "PROBATION", "startDate", "2027-01-01",
                "endDate", "2027-03-31", "basicSalary", 800000), hrOfficer).expect(201).data().path("id").asString();
        api.post("/api/v1/hr/employees/" + teacher + "/contracts", Map.of("type", "PERMANENT", "startDate", "2027-01-01",
                "basicSalary", 900000), hrOfficer).expect(422); // must start after the current one
        api.post("/api/v1/hr/employees/" + teacher + "/contracts", Map.of("type", "PERMANENT", "startDate", "2027-04-01",
                "basicSalary", 950000), hrOfficer).expect(201);
        JsonNode contracts = api.get("/api/v1/hr/employees/" + teacher + "/contracts", admin).expect(200).data();
        assertThat(contracts).hasSize(2);
        assertThat(contracts.get(0).path("status").asString()).isEqualTo("ACTIVE");
        assertThat(contracts.get(1).path("id").asString()).isEqualTo(first);
        assertThat(contracts.get(1).path("status").asString()).isEqualTo("ENDED");
        assertThat(contracts.get(1).path("endDate").asString()).isEqualTo("2027-03-31");

        api.post("/api/v1/hr/employees/" + teacher + "/qualifications", Map.of("name", "Diploma in Education",
                "institution", "Butimba TC", "completionYear", 2019, "level", "DIPLOMA"), hrOfficer).expect(201);
        assertThat(api.get("/api/v1/hr/employees/" + teacher + "/qualifications", admin).expect(200).data()).hasSize(1);

        JsonNode doc = api.upload("POST", "/api/v1/hr/employees/" + teacher + "/documents", "contract.pdf", "application/pdf",
                "%PDF-1.4 contract".getBytes(StandardCharsets.UTF_8), Map.of("documentType", "CONTRACT"), hrOfficer).expect(201).data();
        assertThat(doc.path("type").asString()).isEqualTo("CONTRACT");
        api.upload("POST", "/api/v1/hr/employees/" + teacher + "/documents", "virus.exe", "application/octet-stream",
                new byte[]{1}, null, hrOfficer).expect(422);
        var file = api.raw(MockMvcRequestBuilders.get("/api/v1/hr/employees/" + teacher + "/documents/" + doc.path("id").asString()), admin);
        assertThat(file.getResponse().getStatus()).isEqualTo(200);
        api.delete("/api/v1/hr/employees/" + teacher + "/documents/" + doc.path("id").asString(), hrOfficer).expect(204);

        // payment details on the employee record
        JsonNode updated = api.put("/api/v1/hr/employees/" + teacher, Map.of("firstName", "Rehema", "lastName", "Nyerere",
                "bankName", "NMB", "bankAccountNumber", "2041234567", "tinNumber", "111-222-333"), hrOfficer).expect(200).data();
        assertThat(updated.path("bankAccountNumber").asString()).isEqualTo("2041234567");

        // isolation
        TestApi.OnboardedSchool other = api.onboardSchool("Other");
        api.get("/api/v1/hr/employees/" + teacher + "/contracts", other.adminToken()).expect(404);
    }

    @Test
    void attendanceRegisterAndSummary() {
        String a = api.createTeacher(admin, "Asha", "Juma", null);
        String b = api.createTeacher(admin, "Baraka", "Mollel", null);
        // the server judges "today" in Africa/Dar_es_Salaam, so the test must use the same zone
        LocalDate today = LocalDate.now(ZoneId.of("Africa/Dar_es_Salaam"));
        String day = today.minusDays(1).toString();
        JsonNode register = api.get("/api/v1/hr/attendance?date=" + day, hrOfficer).expect(200).data();
        assertThat(register.path("rows").size()).isGreaterThanOrEqualTo(2);
        api.put("/api/v1/hr/attendance", Map.of("date", today.plusDays(1).toString(), "entries",
                List.of(Map.of("employeeId", a, "status", "PRESENT"))), hrOfficer).expect(422);
        JsonNode saved = api.put("/api/v1/hr/attendance", Map.of("date", day, "entries", List.of(
                Map.of("employeeId", a, "status", "PRESENT", "checkIn", "07:30", "checkOut", "15:30"),
                Map.of("employeeId", b, "status", "ABSENT", "remarks", "Sick"))), hrOfficer).expect(200).data();
        assertThat(saved.path("counts").path("PRESENT").asInt()).isEqualTo(1);
        assertThat(saved.path("counts").path("ABSENT").asInt()).isEqualTo(1);
        JsonNode summary = api.get("/api/v1/hr/attendance/summary?from=" + day + "&to=" + day, admin).expect(200).data();
        Map<String, JsonNode> rows = new HashMap<>();
        summary.path("rows").forEach(r -> rows.put(r.path("employeeId").asString(), r));
        assertThat(rows.get(a).path("present").asInt()).isEqualTo(1);
        assertThat(rows.get(b).path("absent").asInt()).isEqualTo(1);
        String teacherLogin = api.teacherLogin(admin, a, "asha" + school.code().toLowerCase());
        api.put("/api/v1/hr/attendance", Map.of("date", day, "entries", List.of(Map.of("employeeId", a, "status", "PRESENT"))),
                teacherLogin).expect(403);
    }

    @Test
    void leaveIsRequestedWithinTheBalanceAndApprovedBySomeoneElse() {
        JsonNode types = await(() -> {
            JsonNode t = api.get("/api/v1/hr/leave-types", admin).expect(200).data();
            return t.size() >= 6 ? t : null;
        }, "leave defaults");
        String annual = null;
        for (JsonNode t : types) {
            if (t.path("name").asString().equals("Annual leave")) {
                annual = t.path("id").asString();
                assertThat(t.path("annualDays").asInt()).isEqualTo(28);
            }
        }
        String employee = api.createTeacher(admin, "Neema", "Mushi", null);
        String me = api.teacherLogin(admin, employee, "neema" + school.code().toLowerCase());

        // 1–19 March 2027 = 15 working days; then 15 more would exceed 28
        JsonNode request = api.post("/api/v1/hr/leave-requests", Map.of("leaveTypeId", annual, "startDate", "2027-03-01",
                "endDate", "2027-03-19", "reason", "Wedding"), me).expect(201).data();
        assertThat(request.path("days").asInt()).isEqualTo(15);
        assertThat(request.path("ownRequest").asBoolean()).isTrue();
        assertThat(api.post("/api/v1/hr/leave-requests", Map.of("leaveTypeId", annual, "startDate", "2027-03-15",
                "endDate", "2027-03-16"), me).expect(422).body().path("code").asString()).isEqualTo("LEAVE_OVERLAP");
        assertThat(api.post("/api/v1/hr/leave-requests", Map.of("leaveTypeId", annual, "startDate", "2027-06-01",
                "endDate", "2027-06-21"), me).expect(422).body().path("code").asString()).isEqualTo("LEAVE_EXCEEDS_BALANCE");
        api.post("/api/v1/hr/leave-requests", Map.of("employeeId", api.createTeacher(admin, "Other", "Person", null),
                "leaveTypeId", annual, "startDate", "2027-06-01", "endDate", "2027-06-01"), me).expect(403);

        JsonNode mine = api.get("/api/v1/hr/my/leave?year=2027", me).expect(200).data();
        JsonNode balance = null;
        for (JsonNode b : mine.path("balances")) {
            if (b.path("leaveTypeId").asString().equals(annual)) {
                balance = b;
            }
        }
        assertThat(balance.path("pending").asInt()).isEqualTo(15);
        assertThat(balance.path("remaining").asInt()).isEqualTo(13);

        // teachers cannot approve; HR approves; rejection needs a reason
        String id = request.path("id").asString();
        api.post("/api/v1/hr/leave-requests/" + id + "/approve", Map.of(), me).expect(403);
        api.post("/api/v1/hr/leave-requests/" + id + "/reject", Map.of("note", ""), hrOfficer).expect(422);
        JsonNode approved = api.post("/api/v1/hr/leave-requests/" + id + "/approve", Map.of("note", "Enjoy"), hrOfficer).expect(200).data();
        assertThat(approved.path("status").asString()).isEqualTo("APPROVED");
        assertThat(api.get("/api/v1/hr/leave-requests?status=APPROVED", admin).expect(200).body().path("content")).hasSize(1);
        JsonNode after = api.get("/api/v1/hr/employees/" + employee + "/leave-balances?year=2027", admin).expect(200).data();
        for (JsonNode b : after) {
            if (b.path("leaveTypeId").asString().equals(annual)) {
                assertThat(b.path("taken").asInt()).isEqualTo(15);
            }
        }
        // the register shows her on leave on 2 March 2027
        JsonNode register = api.get("/api/v1/hr/attendance?date=2027-03-02", admin).expect(200).data();
        for (JsonNode row : register.path("rows")) {
            if (row.path("employeeId").asString().equals(employee)) {
                assertThat(row.path("onLeave").asBoolean()).isTrue();
                assertThat(row.path("status").asString()).isEqualTo("ON_LEAVE");
            }
        }
        // she may cancel approved leave that has not started
        assertThat(api.post("/api/v1/hr/leave-requests/" + id + "/cancel", null, me).expect(200).data().path("status").asString())
                .isEqualTo("CANCELLED");

        // an HR officer with an employee record cannot approve their own leave
        String hrEmployee = api.createTeacher(admin, "Halima", "Mrisho", null);
        String username = "halima" + school.code().toLowerCase();
        String hrLogin = api.teacherLogin(admin, hrEmployee, username);
        String own = api.post("/api/v1/hr/leave-requests", Map.of("leaveTypeId", annual, "startDate", "2027-07-05",
                "endDate", "2027-07-06"), hrLogin).expect(201).data().path("id").asString();
        String userId = api.login(username, "Mwalimu2026").path("user").path("userId").asString();
        api.put("/api/v1/identity/users/" + userId + "/roles", Map.of("roleIds", List.of(api.roleId(admin, "HR Officer"),
                api.roleId(admin, "Teacher"))), admin).expect(200);
        String asHr = api.token(username, "Mwalimu2026");
        assertThat(api.post("/api/v1/hr/leave-requests/" + own + "/approve", Map.of(), asHr).expect(422).body().path("code").asString())
                .isEqualTo("OWN_LEAVE");
    }

}
