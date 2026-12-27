package com.schoolmanagement.payroll.integration;

import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.schoolmanagement.support.FeeFixtures.await;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Defaults → salaries → unpaid leave → period → calculation → approval by another person → bank file, payslips,
 * statutory summary → payment (month closed, SMS, frozen).
 */
@IntegrationTest
class PayrollIntegrationTest {

    @Autowired
    TestApi api;

    TestApi.OnboardedSchool school;
    String admin;
    String hrOfficer;
    Map<String, String> componentIds;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Payroll");
        admin = school.adminToken();
        String name = "hr" + school.code().toLowerCase();
        api.createUser(admin, name, "Utumishi2026x", null, "HR Officer");
        hrOfficer = api.token(name, "Utumishi2026x");
        componentIds = await(() -> {
            Map<String, String> ids = new HashMap<>();
            api.get("/api/v1/payroll/components", admin).expect(200).data().forEach(c -> ids.put(c.path("code").asString(), c.path("id").asString()));
            return ids.size() >= 10 ? ids : null;
        }, "payroll defaults");
    }

    private String employee(String first, String last, String phone, String account) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("firstName", first);
        body.put("lastName", last);
        body.put("gender", "FEMALE");
        body.put("phone", phone);
        if (account != null) {
            body.put("bankName", "CRDB");
            body.put("bankAccountNumber", account);
            body.put("tinNumber", "123-456-789");
            body.put("nssfNumber", "NSSF" + account.substring(0, 4));
        }
        return api.post("/api/v1/hr/employees", body, admin).expect(201).data().path("id").asString();
    }

    private String standardStructure() {
        for (JsonNode s : api.get("/api/v1/payroll/structures", admin).expect(200).data()) {
            if (s.path("name").asString().equals("Standard")) {
                return s.path("id").asString();
            }
        }
        throw new IllegalStateException("No Standard structure");
    }

    private JsonNode record(JsonNode records, String employeeId) {
        for (JsonNode r : records) {
            if (r.path("employeeId").asString().equals(employeeId)) {
                return r;
            }
        }
        throw new IllegalStateException("No record");
    }

    private static String item(JsonNode record, String code) {
        for (JsonNode i : record.path("items")) {
            if (i.path("code").asString().equals(code)) {
                return i.path("amount").decimalValue().toPlainString();
            }
        }
        return null;
    }

    private MvcResult download(String path, String token) {
        return api.raw(MockMvcRequestBuilders.get(path), token);
    }

    @Test
    void payrollIsCalculatedApprovedByAnotherPersonAndPaid() throws Exception {
        String[] ashaPhone = TestApi.randomPhone();
        String asha = employee("Asha", "Juma", ashaPhone[0], "0150111122223");
        String baraka = employee("Baraka", "Mollel", TestApi.randomPhone()[0], "0150333344445");
        String noSalary = employee("Chiku", "Ally", TestApi.randomPhone()[0], null);
        String structure = standardStructure();

        // salaries: basic per employee; Asha also has housing, HESLB and a loan of her own
        api.post("/api/v1/payroll/employees/" + asha + "/assignments", Map.of("structureId", structure, "basicSalary", 1_200_000,
                "effectiveFrom", "2027-01-01"), hrOfficer).expect(200);
        api.post("/api/v1/payroll/employees/" + baraka + "/assignments", Map.of("structureId", structure, "basicSalary", 1_000_000,
                "effectiveFrom", "2027-01-01"), hrOfficer).expect(200);
        // a raise from March replaces January's salary
        JsonNode barakaPay = api.post("/api/v1/payroll/employees/" + baraka + "/assignments", Map.of("structureId", structure,
                "basicSalary", 1_100_000, "effectiveFrom", "2027-03-01"), hrOfficer).expect(200).data();
        assertThat(barakaPay.path("assignments")).hasSize(2);
        assertThat(barakaPay.path("assignments").get(1).path("effectiveTo").asString()).isEqualTo("2027-02-28");
        api.post("/api/v1/payroll/employees/" + baraka + "/assignments", Map.of("structureId", structure, "basicSalary", 1,
                "effectiveFrom", "2027-02-01"), hrOfficer).expect(422);
        api.post("/api/v1/payroll/employees/" + asha + "/components", Map.of("componentId", componentIds.get("HOUSING"),
                "amount", 100_000, "effectiveFrom", "2027-01-01"), hrOfficer).expect(200);
        api.post("/api/v1/payroll/employees/" + asha + "/components", Map.of("componentId", componentIds.get("HESLB"),
                "effectiveFrom", "2027-01-01", "note", "Loan beneficiary"), hrOfficer).expect(200);
        api.post("/api/v1/payroll/employees/" + asha + "/components", Map.of("componentId", componentIds.get("LOAN"),
                "effectiveFrom", "2027-03-01", "effectiveTo", "2027-05-31"), hrOfficer).expect(422); // amount required
        api.post("/api/v1/payroll/employees/" + asha + "/components", Map.of("componentId", componentIds.get("LOAN"),
                "amount", 50_000, "effectiveFrom", "2027-03-01", "effectiveTo", "2027-05-31"), hrOfficer).expect(200);
        api.post("/api/v1/payroll/employees/" + asha + "/components", Map.of("componentId", componentIds.get("PAYE"),
                "effectiveFrom", "2027-03-01"), hrOfficer).expect(422);

        // Baraka takes two days of approved unpaid leave in March
        String unpaid = null;
        for (JsonNode t : await(() -> {
            JsonNode types = api.get("/api/v1/hr/leave-types", admin).expect(200).data();
            return types.size() >= 6 ? types : null;
        }, "leave defaults")) {
            if (!t.path("paid").asBoolean()) {
                unpaid = t.path("id").asString();
            }
        }
        String leave = api.post("/api/v1/hr/leave-requests", Map.of("employeeId", baraka, "leaveTypeId", unpaid,
                "startDate", "2027-03-01", "endDate", "2027-03-02", "reason", "Family matter"), hrOfficer).expect(201).data().path("id").asString();
        api.post("/api/v1/hr/leave-requests/" + leave + "/approve", Map.of(), admin).expect(200);

        // March 2027 has 23 weekdays; the school counts 22
        JsonNode period = api.post("/api/v1/payroll/periods", Map.of("year", 2027, "month", 3), hrOfficer).expect(201).data();
        assertThat(period.path("workingDays").asInt()).isEqualTo(23);
        assertThat(period.path("name").asString()).isEqualTo("March 2027");
        api.post("/api/v1/payroll/periods", Map.of("year", 2027, "month", 3), hrOfficer).expect(422);
        String periodId = period.path("id").asString();
        api.put("/api/v1/payroll/periods/" + periodId + "/working-days", Map.of("workingDays", 22), hrOfficer).expect(200);
        String run = api.post("/api/v1/payroll/periods/" + periodId + "/runs", null, hrOfficer).expect(201).data().path("id").asString();
        api.post("/api/v1/payroll/periods/" + periodId + "/runs", null, hrOfficer).expect(422);

        // the administrator calculates, so cannot approve; the HR officer recalculates, then the administrator approves
        api.post("/api/v1/payroll/runs/" + run + "/calculate", null, admin).expect(200);
        assertThat(api.post("/api/v1/payroll/runs/" + run + "/approve", null, admin).expect(422).body().path("code").asString())
                .isEqualTo("SAME_PERSON");
        JsonNode calculation = api.post("/api/v1/payroll/runs/" + run + "/calculate", null, hrOfficer).expect(200).data();
        assertThat(calculation.path("run").path("employees").asInt()).isEqualTo(2);
        assertThat(calculation.path("warnings").toString()).contains("Chiku").contains("no salary");
        api.post("/api/v1/payroll/runs/" + run + "/approve", null, hrOfficer).expect(403);

        JsonNode records = api.get("/api/v1/payroll/runs/" + run + "/records", admin).expect(200).data();
        JsonNode a = record(records, asha);
        assertThat(a.path("grossSalary").decimalValue()).isEqualByComparingTo("1300000");
        assertThat(item(a, "NSSF")).isEqualTo("130000.00");
        assertThat(a.path("taxableIncome").decimalValue()).isEqualByComparingTo("1170000");
        assertThat(item(a, "PAYE")).isEqualTo("179000.00");
        assertThat(item(a, "HESLB")).isEqualTo("180000.00");
        assertThat(item(a, "LOAN")).isEqualTo("50000.00");
        assertThat(a.path("netSalary").decimalValue()).isEqualByComparingTo("761000");
        assertThat(a.path("employerContributions").decimalValue()).isEqualByComparingTo("182000");
        JsonNode b = record(records, baraka);
        assertThat(b.path("unpaidLeaveDays").decimalValue()).isEqualByComparingTo("2");
        assertThat(b.path("unpaidLeaveDeduction").decimalValue()).isEqualByComparingTo("100000");
        assertThat(b.path("grossSalary").decimalValue()).isEqualByComparingTo("1000000");
        assertThat(item(b, "PAYE")).isEqualTo("103000.00");
        assertThat(b.path("netSalary").decimalValue()).isEqualByComparingTo("797000");
        assertThat(records.findValuesAsString("employeeId")).doesNotContain(noSalary);

        // bank file only after approval
        assertThat(download("/api/v1/payroll/runs/" + run + "/bank-file", admin).getResponse().getStatus()).isEqualTo(422);
        JsonNode approved = api.post("/api/v1/payroll/runs/" + run + "/approve", null, admin).expect(200).data();
        assertThat(approved.path("status").asString()).isEqualTo("APPROVED");
        assertThat(approved.path("totalNet").decimalValue()).isEqualByComparingTo("1558000");
        api.post("/api/v1/payroll/runs/" + run + "/calculate", null, hrOfficer).expect(422);
        String csv = download("/api/v1/payroll/runs/" + run + "/bank-file", admin).getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).startsWith("Employee number,Employee name,Bank,Account number,Amount,Reference")
                .contains("Asha Juma,CRDB,0150111122223,761000.00").contains("0150333344445,797000.00");

        JsonNode statutory = api.get("/api/v1/payroll/runs/" + run + "/statutory", admin).expect(200).data();
        Map<String, String> totals = new HashMap<>();
        statutory.path("lines").forEach(l -> totals.put(l.path("code").asString(), l.path("total").decimalValue().toPlainString()));
        assertThat(totals).containsEntry("PAYE", "282000.00").containsEntry("NSSF", "230000.00").containsEntry("NSSF_ER", "230000.00")
                .containsEntry("WCF", "11500.00").containsEntry("SDL", "80500.00").containsEntry("HESLB", "180000.00");
        assertThat(statutory.path("employees").get(0).path("tinNumber").asString()).isEqualTo("123-456-789");
        assertThat(download("/api/v1/payroll/runs/" + run + "/statutory.csv", admin).getResponse().getContentAsString()).contains("TOTAL");

        MvcResult payslip = download("/api/v1/payroll/records/" + a.path("id").asString() + "/payslip", admin);
        assertThat(new String(payslip.getResponse().getContentAsByteArray(), 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
        assertThat(download("/api/v1/payroll/runs/" + run + "/payslips", admin).getResponse().getContentAsByteArray().length).isGreaterThan(1000);

        // payment closes the month and notifies each employee
        JsonNode paid = api.post("/api/v1/payroll/runs/" + run + "/pay", Map.of("paymentDate", "2027-03-31", "reference", "EFT-MAR27"),
                admin).expect(200).data();
        assertThat(paid.path("status").asString()).isEqualTo("PAID");
        assertThat(api.get("/api/v1/payroll/periods", admin).expect(200).data().get(0).path("status").asString()).isEqualTo("CLOSED");
        api.post("/api/v1/payroll/runs/" + run + "/pay", Map.of("paymentDate", "2027-03-31"), admin).expect(422);
        api.post("/api/v1/payroll/runs/" + run + "/cancel", null, hrOfficer).expect(422);
        api.post("/api/v1/payroll/periods/" + periodId + "/runs", null, hrOfficer).expect(422);
        JsonNode sms = await(() -> {
            for (JsonNode m : api.get("/api/v1/communications/messages?size=50", admin).expect(200).body().path("content")) {
                if (m.path("type").asString().equals("PAYROLL_PAID") && m.path("message").asString().contains("Asha")) {
                    return m;
                }
            }
            return null;
        }, "salary SMS");
        assertThat(sms.path("message").asString()).contains("March 2027").contains("761,000").contains("EFT-MAR27");
        assertThat(api.get("/api/v1/payroll/employees/" + asha + "/payslips", admin).expect(200).data()).hasSize(1);
        assertThat(api.get("/api/v1/audit/activity-logs?action=APPROVE&entityId=" + run, admin).expect(200).body().path("content")).hasSize(1);

        // the paid payroll is posted: Dr salaries (gross) + employer contributions, Cr bank (net) + statutory liabilities
        JsonNode journal = await(() -> {
            JsonNode list = api.get("/api/v1/accounting/journals?source=PAYROLL", admin).expect(200).body().path("content");
            return list.size() == 1 ? list.get(0) : null;
        }, "payroll journal");
        assertThat(journal.path("sourceId").asString()).isEqualTo(run);
        assertThat(journal.path("date").asString()).isEqualTo("2027-03-31");
        JsonNode lines = api.get("/api/v1/accounting/journals/" + journal.path("id").asString(), admin).expect(200).data();
        Map<String, java.math.BigDecimal> debit = new HashMap<>();
        Map<String, java.math.BigDecimal> credit = new HashMap<>();
        lines.path("lines").forEach(l -> {
            debit.merge(l.path("accountCode").asString(), l.path("debit").decimalValue(), java.math.BigDecimal::add);
            credit.merge(l.path("accountCode").asString(), l.path("credit").decimalValue(), java.math.BigDecimal::add);
        });
        assertThat(debit.get("5000")).isEqualByComparingTo("2300000");
        assertThat(debit.get("5010")).isEqualByComparingTo("322000"); // NSSF_ER 230,000 + WCF 11,500 + SDL 80,500
        assertThat(credit.get("1010")).isEqualByComparingTo("1558000");
        assertThat(credit.get("2100")).isEqualByComparingTo("282000"); // PAYE
        assertThat(credit.get("2110")).isEqualByComparingTo("460000"); // NSSF employee + employer
        assertThat(credit.get("2140")).isEqualByComparingTo("180000"); // HESLB
        assertThat(lines.path("totalDebit").decimalValue()).isEqualByComparingTo(lines.path("totalCredit").decimalValue());

        // another school sees nothing
        TestApi.OnboardedSchool other = api.onboardSchool("Other");
        api.get("/api/v1/payroll/runs/" + run, other.adminToken()).expect(404);
        api.get("/api/v1/payroll/records/" + a.path("id").asString() + "/payslip", other.adminToken()).expect(404);
    }

    @Test
    void ratesAndStructuresAreEditableData() {
        JsonNode components = api.get("/api/v1/payroll/components", admin).expect(200).data();
        JsonNode paye = null;
        for (JsonNode c : components) {
            if (c.path("code").asString().equals("PAYE")) {
                paye = c;
            }
        }
        assertThat(paye.path("rates")).hasSize(5);
        // a non-contiguous table is refused
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("code", "PAYE");
        request.put("name", "PAYE");
        request.put("type", "DEDUCTION");
        request.put("calculation", "TAX_TABLE");
        request.put("taxable", true);
        request.put("statutory", true);
        request.put("sortOrder", 40);
        request.put("active", true);
        request.put("rates", List.of(
                Map.of("effectiveFrom", "2023-07-01", "lowerBound", 0, "upperBound", 300000, "fixedAmount", 0, "ratePercent", 0),
                Map.of("effectiveFrom", "2023-07-01", "lowerBound", 350000, "fixedAmount", 0, "ratePercent", 9)));
        assertThat(api.put("/api/v1/payroll/components/" + paye.path("id").asString(), request, admin).expect(422).body()
                .path("code").asString()).isEqualTo("BRACKETS_NOT_CONTIGUOUS");
        // a new structure with a fixed housing allowance
        JsonNode structure = api.post("/api/v1/payroll/structures", Map.of("name", "Teaching staff", "active", true,
                "components", List.of(Map.of("componentId", componentIds.get("HOUSING"), "defaultAmount", 150000),
                        Map.of("componentId", componentIds.get("PAYE")), Map.of("componentId", componentIds.get("NSSF")))), admin)
                .expect(201).data();
        assertThat(structure.path("components")).hasSize(3);
        api.post("/api/v1/payroll/structures", Map.of("name", "Bad", "active", true,
                "components", List.of(Map.of("componentId", componentIds.get("BASIC")))), admin).expect(422);
        // defaults are idempotent
        assertThat(api.post("/api/v1/payroll/defaults", null, admin).expect(200).data().size()).isEqualTo(components.size());
        api.get("/api/v1/payroll/components", api.token("hr" + school.code().toLowerCase(), "Utumishi2026x")).expect(200);
    }
}
