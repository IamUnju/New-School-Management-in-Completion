package com.schoolmanagement.reporting.integration;

import com.schoolmanagement.shared.security.jwt.JwtTokenService;
import com.schoolmanagement.support.FeeFixtures;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import com.schoolmanagement.support.TestTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Dashboards of the administrator, accountant and HR: figures from the reporting views, cached per school in Redis,
 * isolated between schools, and money hidden from viewers without the finance / payroll permission.
 */
@IntegrationTest
class DashboardIntegrationTest {

    @Autowired
    TestApi api;

    @Autowired
    JwtTokenService jwt;

    TestApi.OnboardedSchool school;
    String admin;
    FeeFixtures fx;
    Map<String, String> classes;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Dash");
        admin = school.adminToken();
        fx = new FeeFixtures(api, admin);
        String yearId = fx.currentYear().path("id").asString();
        String term1 = fx.terms().get(0);
        classes = fx.generateClasses(yearId);
        api.post("/api/v1/core/terms/" + term1 + "/activate", null, admin).expect(200);
        fx.activeStructure(yearId, classes.get("grade:Form 1A"), "Form 1 fees",
                List.of(FeeFixtures.item(fx.categories().get("TUITION"), term1, 300_000)));
        String asha = fx.admit(classes.get("Form 1A"), "Asha", "Juma", true, TestApi.randomPhone()[0]);
        String bahati = fx.admit(classes.get("Form 1B"), "Bahati", "Swai", false, TestApi.randomPhone()[0]);
        api.post("/api/v1/finance/invoices/generate", Map.of("termId", term1), admin).expect(200);
        fx.pay(asha, 100_000, "CASH", null);
        fx.pay(bahati, 50_000, "MPESA", "MP" + System.nanoTime());
        api.createTeacher(admin, "Rehema", "Nyerere", 30);
    }

    private static BigDecimal money(JsonNode node) {
        return node.decimalValue();
    }

    @Test
    void schoolDashboardCountsStudentsFeesAndStaff() {
        JsonNode d = api.get("/api/v1/dashboards/school", admin).expect(200).data();
        assertThat(d.path("academicYearName").asString()).isEqualTo("2027");
        assertThat(d.path("termName").asString()).isEqualTo("Term 1");
        assertThat(d.path("students").path("active").asLong()).isEqualTo(2);
        assertThat(d.path("students").path("female").asLong()).isEqualTo(2);
        assertThat(d.path("students").path("boarders").asLong()).isEqualTo(1);
        assertThat(d.path("students").path("byGrade").findValuesAsString("label")).containsExactly("Form 1");
        assertThat(money(d.path("termFees").path("billed"))).isEqualByComparingTo("600000");
        assertThat(money(d.path("termFees").path("paid"))).isEqualByComparingTo("150000");
        assertThat(money(d.path("termFees").path("percentPaid"))).isEqualByComparingTo("25.00");
        assertThat(money(d.path("collectedToday"))).isEqualByComparingTo("150000");
        assertThat(d.path("feesByGrade")).hasSize(1);
        assertThat(d.path("feesByGrade").get(0).path("students").asLong()).isEqualTo(2);
        assertThat(d.path("staff").path("active").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(d.path("staff").path("teachers").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(d.path("latestResults").isNull() || d.path("latestResults").isMissingNode()).isTrue();
    }

    @Test
    void financeDashboardShowsCollectionsAgeingAndMethods() {
        JsonNode d = api.get("/api/v1/dashboards/finance", admin).expect(200).data();
        assertThat(money(d.path("collectedToday"))).isEqualByComparingTo("150000");
        assertThat(money(d.path("collectedThisMonth"))).isEqualByComparingTo("150000");
        assertThat(d.path("dailyCollections")).hasSize(30);
        Map<String, BigDecimal> byMethod = new LinkedHashMap<>();
        d.path("collectionsByMethod").forEach(m -> byMethod.put(m.path("label").asString(), money(m.path("amount"))));
        assertThat(byMethod.get("Cash")).isEqualByComparingTo("100000");
        assertThat(byMethod.get("M-Pesa")).isEqualByComparingTo("50000");
        assertThat(d.path("ageing").findValuesAsString("bucket")).containsExactly("NOT_DUE", "1_30", "31_60", "61_90", "OVER_90");
        BigDecimal ageingTotal = BigDecimal.ZERO;
        for (JsonNode bucket : d.path("ageing")) {
            ageingTotal = ageingTotal.add(money(bucket.path("amount")));
        }
        assertThat(ageingTotal).isEqualByComparingTo("450000");
        assertThat(money(d.path("outstanding"))).isEqualByComparingTo("450000");
        assertThat(d.path("debtors").asLong()).isEqualTo(2);
        assertThat(d.has("cash")).isTrue();
    }

    @Test
    void hrDashboardCountsStaff() {
        JsonNode d = api.get("/api/v1/dashboards/hr", admin).expect(200).data();
        assertThat(d.path("totalStaff").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(d.path("teachers").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(d.path("pendingLeaveRequests").asLong()).isZero();
        assertThat(d.path("payroll")).isEmpty();
    }

    @Test
    void dashboardsAreCachedPerSchoolAndIsolated() {
        JsonNode first = api.get("/api/v1/dashboards/school", admin).expect(200).data();
        String student = fx.admit(classes.get("Form 1A"), "Cheupe", "Ally", false, TestApi.randomPhone()[0]);
        JsonNode second = api.get("/api/v1/dashboards/school", admin).expect(200).data();
        // served from the cache: same snapshot, the new student appears after the short TTL
        assertThat(second.path("generatedAt").asString()).isEqualTo(first.path("generatedAt").asString());
        assertThat(second.path("students").path("active").asLong()).isEqualTo(2);
        assertThat(student).isNotBlank();

        TestApi.OnboardedSchool other = api.onboardSchool("DashOther");
        JsonNode otherDashboard = api.get("/api/v1/dashboards/school", other.adminToken()).expect(200).data();
        assertThat(otherDashboard.path("students").path("active").asLong()).isZero();
        assertThat(money(otherDashboard.path("collectedToday"))).isEqualByComparingTo("0");
        assertThat(money(api.get("/api/v1/dashboards/finance", other.adminToken()).expect(200).data().path("outstanding")))
                .isEqualByComparingTo("0");
    }

    @Test
    void figuresFollowThePermissionsOfTheViewer() {
        String teacherEmployee = api.createTeacher(admin, "Juma", "Kassim", 30);
        String teacher = api.teacherLogin(admin, teacherEmployee, "juma" + school.code().toLowerCase());
        api.get("/api/v1/dashboards/school", teacher).expect(403);
        api.get("/api/v1/dashboards/finance", teacher).expect(403);
        api.get("/api/v1/dashboards/hr", teacher).expect(403);

        // a dashboard viewer without FINANCE_VIEW sees no money; without PAYROLL_VIEW no salaries
        String academic = TestTokens.bearer(jwt, school.schoolId(), "DASHBOARD_VIEW").substring("Bearer ".length());
        JsonNode d = api.get("/api/v1/dashboards/school", academic).expect(200).data();
        assertThat(d.path("students").path("active").asLong()).isEqualTo(2);
        assertThat(d.path("termFees").isNull() || d.path("termFees").isMissingNode()).isTrue();
        assertThat(d.path("feesByGrade")).isEmpty();
        api.get("/api/v1/dashboards/finance", academic).expect(403);

        String hrOnly = TestTokens.bearer(jwt, school.schoolId(), "HR_EMPLOYEE_VIEW").substring("Bearer ".length());
        assertThat(api.get("/api/v1/dashboards/hr", hrOnly).expect(200).data().path("payroll")).isEmpty();
    }
}
