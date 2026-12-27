package com.schoolmanagement.shared.performance;

import com.schoolmanagement.support.CountingStatementInspector;
import com.schoolmanagement.support.FeeFixtures;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * N+1 guard: the busiest list screens must run the same number of SQL statements for 3 rows as for 9 (lazy
 * associations load in batches, and per-row lookups are done in bulk). A small allowance covers batch boundaries.
 */
@IntegrationTest
class QueryCountIntegrationTest {

    private static final long ALLOWANCE = 2;

    @Autowired
    TestApi api;

    String admin;
    FeeFixtures fx;
    Map<String, String> classes;
    String term1;
    String firstStudent;

    @BeforeEach
    void setUp() {
        TestApi.OnboardedSchool school = api.onboardSchool("Queries");
        admin = school.adminToken();
        fx = new FeeFixtures(api, admin);
        String yearId = fx.currentYear().path("id").asString();
        term1 = fx.terms().get(0);
        classes = fx.generateClasses(yearId);
        fx.activeStructure(yearId, classes.get("grade:Form 1A"), "Form 1 fees",
                List.of(FeeFixtures.item(fx.categories().get("TUITION"), term1, 100_000)));
    }

    private void addStudents(int count, int from) {
        for (int i = from; i < from + count; i++) {
            api.createTeacher(admin, "Teacher" + i, "Query" + i, 30);
            String id = fx.admit(classes.get("Form 1A"), "Student" + i, "Query" + i, i % 2 == 0, TestApi.randomPhone()[0]);
            api.post("/api/v1/finance/invoices/generate", Map.of("termId", term1), admin).expect(200);
            fx.pay(id, 10_000, "CASH", null);
        }
    }

    private long statementsFor(Supplier<?> request) {
        request.get(); // warm caches (permissions, reference data) so both measurements compare the same work
        CountingStatementInspector.reset();
        request.get();
        return CountingStatementInspector.count();
    }

    @Test
    void listScreensDoNotQueryPerRow() {
        Map<String, Supplier<?>> screens = new LinkedHashMap<>();
        screens.put("students", () -> api.get("/api/v1/students?size=50", admin).expect(200));
        screens.put("invoices", () -> api.get("/api/v1/finance/invoices?size=50", admin).expect(200));
        screens.put("payments", () -> api.get("/api/v1/finance/payments?size=50", admin).expect(200));
        screens.put("debtors", () -> api.get("/api/v1/finance/debtors?size=50", admin).expect(200));
        screens.put("statement", () -> api.get("/api/v1/finance/students/" + firstStudent + "/statement", admin).expect(200));
        screens.put("hr employees", () -> api.get("/api/v1/hr/employees?size=50", admin).expect(200));
        screens.put("attendance register", () -> api.get("/api/v1/students/attendance/register?classId=" + classes.get("Form 1A"),
                admin).expect(200));

        addStudents(3, 0);
        firstStudent = api.get("/api/v1/students?size=1", admin).expect(200).body().path("content").get(0).path("id").asString();
        for (int i = 0; i < 2; i++) {
            fx.pay(firstStudent, 1_000, "CASH", null);
        }
        Map<String, Long> small = new LinkedHashMap<>();
        screens.forEach((name, screen) -> small.put(name, statementsFor(screen)));
        addStudents(6, 3);
        for (int i = 0; i < 6; i++) {
            fx.pay(firstStudent, 1_000, "CASH", null);
        }
        Map<String, Long> large = new LinkedHashMap<>();
        screens.forEach((name, screen) -> large.put(name, statementsFor(screen)));

        List<String> growing = screens.keySet().stream().filter(name -> large.get(name) > small.get(name) + ALLOWANCE)
                .map(name -> name + ": 3 rows → " + small.get(name) + " statements, 9 rows → " + large.get(name)).toList();
        assertThat(growing).as("list screens whose SQL grows with the number of rows").isEmpty();
    }
}
