package com.schoolmanagement.accounting.integration;

import com.schoolmanagement.support.FeeFixtures;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.schoolmanagement.support.FeeFixtures.await;
import static com.schoolmanagement.support.FeeFixtures.item;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Double entry end to end: fee payment → journal, reversal → reversing journal, expense request → approval by another
 * person → bill → payments → journals, other income, manual journals, period closing, budgets, reports and exports.
 */
@IntegrationTest
class AccountingIntegrationTest {

    @Autowired
    TestApi api;

    TestApi.OnboardedSchool school;
    String admin;
    String accountant;
    Map<String, String> accounts;
    String today;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Ledger");
        admin = school.adminToken();
        String name = "acc" + school.code().toLowerCase();
        api.createUser(admin, name, "Hesabu2026x", null, "Accountant");
        accountant = api.token(name, "Hesabu2026x");
        // the chart of accounts is created by a listener of SchoolRegisteredEvent
        accounts = await(() -> {
            Map<String, String> byCode = new HashMap<>();
            api.get("/api/v1/accounting/accounts", admin).expect(200).data()
                    .forEach(a -> byCode.put(a.path("code").asString(), a.path("id").asString()));
            return byCode.size() >= 25 ? byCode : null;
        }, "chart of accounts");
        today = LocalDate.now(ZoneId.of("Africa/Dar_es_Salaam")).toString();
    }

    private JsonNode journals(String source) {
        return api.get("/api/v1/accounting/journals?size=50" + (source == null ? "" : "&source=" + source), admin).expect(200)
                .body().path("content");
    }

    private static BigDecimal line(JsonNode journal, String code, String side) {
        BigDecimal total = BigDecimal.ZERO;
        for (JsonNode l : journal.path("lines")) {
            if (l.path("accountCode").asString().equals(code)) {
                total = total.add(l.path(side).decimalValue());
            }
        }
        return total;
    }

    private static Map<String, BigDecimal> figures(JsonNode report) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        report.path("summary").forEach(f -> map.put(f.path("label").asString(), f.path("value").decimalValue()));
        return map;
    }

    private Map<String, Object> journalLine(String code, long debit, long credit) {
        Map<String, Object> l = new LinkedHashMap<>();
        l.put("accountId", accounts.get(code));
        l.put("debit", debit);
        l.put("credit", credit);
        return l;
    }

    @Test
    void feePaymentsPostJournalsAndReversalsPostReversingJournals() {
        FeeFixtures fx = new FeeFixtures(api, admin);
        String yearId = fx.currentYear().path("id").asString();
        List<String> terms = fx.terms();
        Map<String, String> classes = fx.generateClasses(yearId);
        Map<String, String> categories = fx.categories();
        fx.activeStructure(yearId, classes.get("grade:Form 1A"), "Form 1 fees", List.of(item(categories.get("TUITION"), terms.get(0), 500_000)));
        String neema = fx.admit(classes.get("Form 1A"), "Neema", "Kweka", false, TestApi.randomPhone()[0]);
        api.post("/api/v1/finance/invoices/generate", Map.of("termId", terms.get(0)), admin).expect(200);

        String paymentId = new FeeFixtures(api, accountant).pay(neema, 300_000, "CASH", null).path("id").asString();
        String mobileId = new FeeFixtures(api, accountant).pay(neema, 100_000, "MPESA", "MP" + System.nanoTime()).path("id").asString();
        JsonNode posted = await(() -> journals("FEE_PAYMENT").size() == 2 ? journals("FEE_PAYMENT") : null, "fee journals");
        String cashJournal = null;
        for (JsonNode j : posted) {
            if (j.path("sourceId").asString().equals(paymentId)) {
                cashJournal = j.path("id").asString();
            }
        }
        JsonNode journal = api.get("/api/v1/accounting/journals/" + cashJournal, accountant).expect(200).data();
        assertThat(journal.path("status").asString()).isEqualTo("POSTED");
        assertThat(line(journal, "1000", "debit")).isEqualByComparingTo("300000");
        assertThat(line(journal, "4000", "credit")).isEqualByComparingTo("300000");
        assertThat(journal.path("totalDebit").decimalValue()).isEqualByComparingTo(journal.path("totalCredit").decimalValue());

        // the mobile-money payment went to the mobile-money account
        JsonNode balances = api.get("/api/v1/accounting/accounts", admin).expect(200).data();
        for (JsonNode a : balances) {
            if (a.path("code").asString().equals("1020")) {
                assertThat(a.path("balance").decimalValue()).isEqualByComparingTo("100000");
            }
        }
        // automatic journals cannot be reversed by hand
        assertThat(api.post("/api/v1/accounting/journals/" + cashJournal + "/reverse", Map.of("reason", "Mistake"), admin)
                .expect(422).body().path("code").asString()).isEqualTo("AUTOMATIC_JOURNAL");

        // reversing the cash payment (accountant requests, administrator approves) posts the mirror journal
        String requestId = api.post("/api/v1/finance/payments/" + paymentId + "/reversal-requests",
                Map.of("reason", "Wrong student"), accountant).expect(201).data().path("id").asString();
        api.post("/api/v1/finance/reversal-requests/" + requestId + "/approve", Map.of("note", "Checked"), admin).expect(200);
        JsonNode reversal = await(() -> journals("FEE_REVERSAL").size() == 1 ? journals("FEE_REVERSAL").get(0) : null, "reversal journal");
        assertThat(reversal.path("reversalOf").asString()).isEqualTo(cashJournal);
        JsonNode reversalDetail = api.get("/api/v1/accounting/journals/" + reversal.path("id").asString(), admin).expect(200).data();
        assertThat(line(reversalDetail, "1000", "credit")).isEqualByComparingTo("300000");
        assertThat(line(reversalDetail, "4000", "debit")).isEqualByComparingTo("300000");
        JsonNode original = api.get("/api/v1/accounting/journals/" + cashJournal, admin).expect(200).data();
        assertThat(original.path("status").asString()).isEqualTo("REVERSED");
        assertThat(original.path("reversedBy").asString()).isEqualTo(reversal.path("id").asString());

        // reports: only the mobile payment remains as income; the trial balance balances
        JsonNode income = api.get("/api/v1/accounting/reports/INCOME_STATEMENT?from=" + today + "&to=" + today, accountant).expect(200).data();
        assertThat(figures(income).get("Total income")).isEqualByComparingTo("100000");
        JsonNode trial = api.get("/api/v1/accounting/reports/TRIAL_BALANCE?to=" + today, accountant).expect(200).data();
        assertThat(figures(trial).get("Total debits")).isEqualByComparingTo(figures(trial).get("Total credits"));
        JsonNode cash = api.get("/api/v1/accounting/reports/CASH_FLOW?from=" + today + "&to=" + today, accountant).expect(200).data();
        assertThat(figures(cash).get("Closing cash")).isEqualByComparingTo("100000");
        assertThat(mobileId).isNotBlank();

        // the audit trail has the posted journals
        assertThat(api.get("/api/v1/audit/activity-logs?entityId=" + cashJournal, admin).expect(200).body().path("content").size()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void expensesNeedApprovalByAnotherPersonAndArePostedWhenPaid() {
        String utilities = null;
        String other = null;
        for (JsonNode c : api.get("/api/v1/accounting/categories", accountant).expect(200).data().path("expense")) {
            if (c.path("name").asString().equals("Utilities")) {
                utilities = c.path("id").asString();
            }
            if (c.path("name").asString().equals("Other expenses")) {
                other = c.path("id").asString();
            }
        }
        // the accountant requests; cannot approve (no ACCOUNTING_EXPENSE_APPROVE)
        JsonNode request = api.post("/api/v1/accounting/expense-requests", Map.of("amount", 200_000, "purpose", "Electricity for November",
                "categoryId", utilities), accountant).expect(201).data();
        String requestId = request.path("id").asString();
        assertThat(request.path("status").asString()).isEqualTo("PENDING");
        assertThat(request.path("waitingForRole").asString()).isEqualTo("School Administrator");
        api.post("/api/v1/accounting/expense-requests/" + requestId + "/approve", Map.of(), accountant).expect(403);
        // nothing can be recorded before approval
        api.post("/api/v1/accounting/expenses", Map.of("requestId", requestId, "categoryId", utilities, "amount", 200_000,
                "date", today), admin).expect(422);
        // it appears in the administrator's approvals inbox
        JsonNode inbox = api.get("/api/v1/approvals/inbox", admin).expect(200).data();
        assertThat(inbox.findValuesAsString("entityId")).contains(requestId);
        JsonNode approved = api.post("/api/v1/accounting/expense-requests/" + requestId + "/approve", Map.of("note", "OK"), admin)
                .expect(200).data();
        assertThat(approved.path("status").asString()).isEqualTo("APPROVED");

        // the administrator's own request cannot be approved by the administrator
        String own = api.post("/api/v1/accounting/expense-requests", Map.of("amount", 10_000, "purpose", "Stationery"), admin)
                .expect(201).data().path("id").asString();
        assertThat(api.post("/api/v1/accounting/expense-requests/" + own + "/approve", Map.of(), admin).expect(422).body()
                .path("code").asString()).isEqualTo("SAME_PERSON");
        // a request rejected from the generic inbox
        String rejected = api.post("/api/v1/accounting/expense-requests", Map.of("amount", 90_000, "purpose", "New sofa"), accountant)
                .expect(201).data().path("id").asString();
        String approvalId = null;
        for (JsonNode r : api.get("/api/v1/approvals/inbox", admin).expect(200).data()) {
            if (r.path("entityId").asString().equals(rejected)) {
                approvalId = r.path("id").asString();
            }
        }
        api.post("/api/v1/approvals/" + approvalId + "/reject", Map.of("comment", "Not needed"), admin).expect(200);
        assertThat(api.get("/api/v1/accounting/expense-requests?status=REJECTED", admin).expect(200).body().path("content").findValuesAsString("id")).contains(rejected);
        api.post("/api/v1/accounting/expenses", Map.of("requestId", rejected, "categoryId", other, "amount", 90_000,
                "date", today), admin).expect(422);

        // bill: not above the approved amount
        assertThat(api.post("/api/v1/accounting/expenses", Map.of("requestId", requestId, "categoryId", utilities, "amount", 250_000,
                "date", today), admin).expect(422).body().path("code").asString()).isEqualTo("EXPENSE_ABOVE_APPROVED");
        String expenseId = api.post("/api/v1/accounting/expenses", Map.of("requestId", requestId, "categoryId", utilities,
                "amount", 200_000, "date", today, "supplier", "TANESCO"), admin).expect(201).data().path("id").asString();
        api.post("/api/v1/accounting/expenses", Map.of("requestId", requestId, "categoryId", utilities, "amount", 200_000,
                "date", today), admin).expect(422);

        // two payments; the second may not overpay
        JsonNode partly = api.post("/api/v1/accounting/expenses/" + expenseId + "/payments", Map.of("amount", 150_000, "date", today,
                "paidFrom", "BANK", "reference", "CHQ-001"), admin).expect(201).data();
        assertThat(partly.path("status").asString()).isEqualTo("PARTIALLY_PAID");
        assertThat(api.post("/api/v1/accounting/expenses/" + expenseId + "/payments", Map.of("amount", 60_000, "date", today,
                "paidFrom", "CASH"), admin).expect(422).body().path("code").asString()).isEqualTo("EXPENSE_OVERPAID");
        JsonNode paid = api.post("/api/v1/accounting/expenses/" + expenseId + "/payments", Map.of("amount", 50_000, "date", today,
                "paidFrom", "CASH"), admin).expect(201).data();
        assertThat(paid.path("status").asString()).isEqualTo("PAID");
        assertThat(paid.path("payments")).hasSize(2);
        assertThat(paid.path("payments").get(0).path("journalReference").asString()).startsWith("JV-");

        JsonNode expenseJournals = journals("EXPENSE_PAYMENT");
        assertThat(expenseJournals).hasSize(2);
        JsonNode first = api.get("/api/v1/accounting/journals/" + expenseJournals.get(1).path("id").asString(), admin).expect(200).data();
        assertThat(line(first, "5200", "debit").add(line(first, "5200", "credit"))).isPositive();

        JsonNode report = api.get("/api/v1/accounting/reports/EXPENSES?from=" + today + "&to=" + today, admin).expect(200).data();
        assertThat(figures(report).get("Total expenses (ledger)")).isEqualByComparingTo("200000");
        assertThat(figures(report).get("Unpaid bills")).isEqualByComparingTo("0");
        JsonNode cash = api.get("/api/v1/accounting/reports/CASH_FLOW?from=" + today + "&to=" + today, admin).expect(200).data();
        assertThat(figures(cash).get("Net change")).isEqualByComparingTo("-200000");
    }

    @Test
    void manualJournalsPeriodsBudgetsReportsAndExports() throws Exception {
        // a journal must balance
        assertThat(api.post("/api/v1/accounting/journals", Map.of("date", today, "description", "Bad",
                "lines", List.of(journalLine("1010", 1_000_000, 0), journalLine("3000", 0, 900_000))), accountant)
                .expect(422).body().path("code").asString()).isEqualTo("JOURNAL_UNBALANCED");
        JsonNode opening = api.post("/api/v1/accounting/journals", Map.of("date", today, "description", "Opening bank balance",
                "lines", List.of(journalLine("1010", 1_000_000, 0), journalLine("3000", 0, 1_000_000))), accountant).expect(201).data();
        assertThat(opening.path("referenceNumber").asString()).startsWith("JV-" + today.substring(0, 4) + "-");

        // other income: Dr mobile money, Cr donations
        String donations = null;
        for (JsonNode c : api.get("/api/v1/accounting/categories", accountant).expect(200).data().path("income")) {
            if (c.path("name").asString().equals("Donations and grants")) {
                donations = c.path("id").asString();
            }
        }
        JsonNode income = api.post("/api/v1/accounting/income", Map.of("categoryId", donations, "amount", 300_000, "date", today,
                "receivedInto", "MOBILE", "description", "Alumni gift"), accountant).expect(201).data();
        assertThat(income.path("journalReference").asString()).startsWith("JV-");

        JsonNode sheet = api.get("/api/v1/accounting/reports/BALANCE_SHEET?to=" + today, accountant).expect(200).data();
        assertThat(figures(sheet).get("Total assets")).isEqualByComparingTo("1300000");
        assertThat(figures(sheet).get("Difference")).isEqualByComparingTo("0");
        JsonNode statement = api.get("/api/v1/accounting/reports/INCOME_STATEMENT?from=" + today + "&to=" + today, accountant)
                .expect(200).data();
        assertThat(figures(statement).get("Surplus / (deficit)")).isEqualByComparingTo("300000");

        // closing the period blocks postings; reopening allows them again (accountant may not close)
        JsonNode period = api.get("/api/v1/accounting/periods", admin).expect(200).data().get(0);
        String periodId = period.path("id").asString();
        assertThat(period.path("journals").asLong()).isEqualTo(2);
        api.post("/api/v1/accounting/periods/" + periodId + "/close", null, accountant).expect(403);
        api.post("/api/v1/accounting/periods/" + periodId + "/close", null, admin).expect(200);
        assertThat(api.post("/api/v1/accounting/journals", Map.of("date", today, "description", "Late",
                "lines", List.of(journalLine("1000", 5_000, 0), journalLine("4200", 0, 5_000))), accountant)
                .expect(422).body().path("code").asString()).isEqualTo("PERIOD_CLOSED");
        api.post("/api/v1/accounting/periods/" + periodId + "/reopen", null, admin).expect(200);

        // a manual journal is reversed once
        String openingId = opening.path("id").asString();
        JsonNode reversed = api.post("/api/v1/accounting/journals/" + openingId + "/reverse", Map.of("reason", "Wrong amount"), accountant)
                .expect(200).data();
        assertThat(reversed.path("reversalOf").asString()).isEqualTo(openingId);
        api.post("/api/v1/accounting/journals/" + openingId + "/reverse", Map.of("reason", "Again"), accountant).expect(422);

        // budget for the year: one approved budget per year; budget vs actual
        String yearId = new FeeFixtures(api, admin).currentYear().path("id").asString();
        String budgetId = api.post("/api/v1/accounting/budgets", Map.of("academicYearId", yearId, "name", "Budget 2027"), accountant)
                .expect(201).data().path("id").asString();
        api.post("/api/v1/accounting/budgets/" + budgetId + "/approve", null, accountant).expect(422); // empty
        api.put("/api/v1/accounting/budgets/" + budgetId, Map.of("name", "Budget 2027", "lines", List.of(
                Map.of("accountId", accounts.get("1010"), "amount", 5)) ), accountant).expect(422);
        JsonNode budget = api.put("/api/v1/accounting/budgets/" + budgetId, Map.of("name", "Budget 2027", "lines", List.of(
                Map.of("accountId", accounts.get("4100"), "amount", 1_000_000),
                Map.of("accountId", accounts.get("5200"), "amount", 400_000, "notes", "Power and water"))), accountant).expect(200).data();
        assertThat(budget.path("total").decimalValue()).isEqualByComparingTo("1400000");
        api.post("/api/v1/accounting/budgets/" + budgetId + "/approve", null, accountant).expect(200);
        String second = api.post("/api/v1/accounting/budgets", Map.of("academicYearId", yearId, "name", "Revised"), accountant)
                .expect(201).data().path("id").asString();
        api.put("/api/v1/accounting/budgets/" + second, Map.of("name", "Revised", "lines", List.of(
                Map.of("accountId", accounts.get("4100"), "amount", 1))), accountant).expect(200);
        assertThat(api.post("/api/v1/accounting/budgets/" + second + "/approve", null, accountant).expect(422).body()
                .path("code").asString()).isEqualTo("BUDGET_EXISTS");
        api.put("/api/v1/accounting/budgets/" + budgetId, Map.of("name", "Changed", "lines", List.of()), accountant).expect(422);

        JsonNode vsActual = api.get("/api/v1/accounting/reports/BUDGET_VS_ACTUAL?budgetId=" + budgetId, accountant).expect(200).data();
        JsonNode incomeRow = vsActual.path("sections").get(0).path("rows").get(0);
        assertThat(incomeRow.path("values").get(0).decimalValue()).isEqualByComparingTo("1000000");
        if (!LocalDate.parse(today).isBefore(LocalDate.parse(vsActual.path("from").asString()))
                && !LocalDate.parse(today).isAfter(LocalDate.parse(vsActual.path("to").asString()))) {
            assertThat(incomeRow.path("values").get(1).decimalValue()).isEqualByComparingTo("300000");
        }
        JsonNode revenue = api.get("/api/v1/accounting/reports/REVENUE?from=" + today + "&to=" + today, accountant).expect(200).data();
        assertThat(figures(revenue).get("Total income")).isEqualByComparingTo("300000");
        api.get("/api/v1/accounting/reports/NOPE", accountant).expect(422);

        // exports
        MvcResult pdf = api.raw(MockMvcRequestBuilders.get("/api/v1/accounting/reports/BALANCE_SHEET/export?format=pdf&to=" + today), accountant);
        assertThat(pdf.getResponse().getStatus()).isEqualTo(200);
        assertThat(new String(pdf.getResponse().getContentAsByteArray(), 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
        MvcResult xlsx = api.raw(MockMvcRequestBuilders.get("/api/v1/accounting/reports/REVENUE/export?format=xlsx&from=" + today
                + "&to=" + today), accountant);
        assertThat(xlsx.getResponse().getStatus()).isEqualTo(200);
        assertThat(new String(xlsx.getResponse().getContentAsByteArray(), 0, 2, StandardCharsets.ISO_8859_1)).isEqualTo("PK");
        MvcResult budgetPdf = api.raw(MockMvcRequestBuilders.get("/api/v1/accounting/reports/BUDGET_VS_ACTUAL/export?budgetId=" + budgetId), accountant);
        assertThat(budgetPdf.getResponse().getContentAsByteArray().length).isGreaterThan(1000);

        // another school sees none of it
        TestApi.OnboardedSchool other = api.onboardSchool("OtherLedger");
        api.get("/api/v1/accounting/journals/" + openingId, other.adminToken()).expect(404);
        api.get("/api/v1/accounting/budgets/" + budgetId, other.adminToken()).expect(404);
        assertThat(api.get("/api/v1/accounting/journals", other.adminToken()).expect(200).body().path("content")).isEmpty();
        api.post("/api/v1/accounting/periods/" + periodId + "/close", null, other.adminToken()).expect(404);
    }
}
