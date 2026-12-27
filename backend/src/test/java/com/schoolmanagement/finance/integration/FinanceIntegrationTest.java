package com.schoolmanagement.finance.integration;

import com.schoolmanagement.finance.infrastructure.adapter.WebhookSignatures;
import com.schoolmanagement.support.FeeFixtures;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static com.schoolmanagement.support.FeeFixtures.item;
import static org.assertj.core.api.Assertions.assertThat;

/** Fee setup → invoices → payments (allocation, credit, receipts) → reversal → webhook → debtors, per school. */
@IntegrationTest
class FinanceIntegrationTest {

    @Autowired
    TestApi api;

    TestApi.OnboardedSchool school;
    FeeFixtures fx;
    String yearId;
    List<String> terms;
    Map<String, String> classes;
    Map<String, String> categories;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Fees");
        fx = new FeeFixtures(api, school.adminToken());
        yearId = fx.currentYear().path("id").asString();
        terms = fx.terms();
        classes = fx.generateClasses(yearId);
        categories = fx.categories();
    }

    private String form1Structure() {
        return fx.activeStructure(yearId, classes.get("grade:Form 1A"), "Form 1 fees 2027", List.of(
                item(categories.get("TUITION"), terms.get(0), 500_000),
                item(categories.get("TUITION"), terms.get(1), 500_000),
                item(categories.get("BOARDING"), terms.get(0), 300_000),
                item(categories.get("EXAMINATION"), null, 50_000),
                item(categories.get("TRANSPORT"), terms.get(0), 80_000)));
    }

    private JsonNode generate(String termId) {
        return api.post("/api/v1/finance/invoices/generate", Map.of("termId", termId), school.adminToken()).expect(200).data();
    }

    private JsonNode invoicesOf(String studentId) {
        return api.get("/api/v1/finance/invoices?studentId=" + studentId + "&sort=invoiceNumber", school.adminToken()).expect(200)
                .body().path("content");
    }

    @Test
    void invoicesFollowTheStructureAreIdempotentAndPaymentsPayTheOldestFirst() {
        form1Structure();
        String neema = fx.admit(classes.get("Form 1A"), "Neema", "Mushi", false, TestApi.randomPhone()[0]);
        String baraka = fx.admit(classes.get("Form 1B"), "Baraka", "Lyimo", true, TestApi.randomPhone()[0]);
        api.post("/api/v1/finance/students/" + baraka + "/optional-fees",
                Map.of("categoryId", categories.get("TRANSPORT"), "academicYearId", yearId), school.adminToken()).expect(200);
        api.post("/api/v1/finance/students/" + baraka + "/discounts", Map.of("categoryId", categories.get("TUITION"),
                "type", "PERCENTAGE", "value", 10, "reason", "Sibling discount"), school.adminToken()).expect(200);

        JsonNode first = generate(terms.get(0));
        assertThat(first.path("created").asInt()).isEqualTo(2);
        JsonNode again = generate(terms.get(0));
        assertThat(again.path("created").asInt()).isZero();
        assertThat(again.path("alreadyInvoiced").asInt()).isEqualTo(2);

        // day scholar: tuition + annual examination fee; boarder: −10% tuition + boarding + exam + transport
        assertThat(invoicesOf(neema).get(0).path("totalAmount").decimalValue()).isEqualByComparingTo("550000");
        assertThat(invoicesOf(neema).get(0).path("invoiceNumber").asString()).matches(school.code().toUpperCase() + "-INV-2027-\\d{5}");
        JsonNode barakaInvoice = invoicesOf(baraka).get(0);
        assertThat(barakaInvoice.path("totalAmount").decimalValue()).isEqualByComparingTo("880000");
        assertThat(barakaInvoice.path("discountAmount").decimalValue()).isEqualByComparingTo("50000");

        // term 2 has no annual fee any more
        assertThat(generate(terms.get(1)).path("created").asInt()).isEqualTo(2);
        JsonNode neemaInvoices = invoicesOf(neema);
        assertThat(neemaInvoices).hasSize(2);
        assertThat(neemaInvoices.get(1).path("totalAmount").decimalValue()).isEqualByComparingTo("500000");

        JsonNode payment = fx.pay(neema, 600_000, "CASH", null);
        assertThat(payment.path("receiptNumber").asString()).matches(school.code().toUpperCase() + "-RCT-\\d{4}-000001");
        assertThat(payment.path("allocations")).hasSize(2);
        assertThat(payment.path("allocations").get(0).path("amount").decimalValue()).isEqualByComparingTo("550000");
        assertThat(payment.path("allocations").get(1).path("amount").decimalValue()).isEqualByComparingTo("50000");
        neemaInvoices = invoicesOf(neema);
        assertThat(neemaInvoices.get(0).path("status").asString()).isEqualTo("PAID");
        assertThat(neemaInvoices.get(1).path("status").asString()).isEqualTo("PARTIALLY_PAID");
        assertThat(neemaInvoices.get(1).path("balance").decimalValue()).isEqualByComparingTo("450000");

        JsonNode statement = api.get("/api/v1/finance/students/" + neema + "/statement", school.adminToken()).expect(200).data();
        assertThat(statement.path("totalBilled").decimalValue()).isEqualByComparingTo("1050000");
        assertThat(statement.path("balance").decimalValue()).isEqualByComparingTo("450000");
        assertThat(statement.path("controlNumber").asString()).startsWith(school.code().toUpperCase());
        JsonNode entries = statement.path("entries");
        assertThat(entries.get(entries.size() - 1).path("runningBalance").decimalValue()).isEqualByComparingTo("450000");

        // the same bank slip cannot be recorded twice; a bank payment needs its reference
        fx.pay(baraka, 1_000_000, "BANK", "NMB-778812");
        api.post("/api/v1/finance/payments", Map.of("studentId", baraka, "amount", 10, "paymentMethodId", fx.methodId("BANK"),
                "reference", "NMB-778812"), school.adminToken()).expect(422);
        api.post("/api/v1/finance/payments", Map.of("studentId", baraka, "amount", 10, "paymentMethodId", fx.methodId("BANK")),
                school.adminToken()).expect(422);

        // receipts download as PDF
        MvcResult pdf = api.raw(MockMvcRequestBuilders.get("/api/v1/finance/payments/" + payment.path("id").asString() + "/receipt"),
                school.adminToken());
        assertThat(pdf.getResponse().getStatus()).isEqualTo(200);
        assertThat(pdf.getResponse().getContentType()).isEqualTo(MediaType.APPLICATION_PDF_VALUE);
        assertThat(new String(pdf.getResponse().getContentAsByteArray(), 0, 4)).isEqualTo("%PDF");

        // debtors: Baraka owes 880,000 + 450,000 − 1,000,000 = 330,000, Neema 450,000 (largest first)
        JsonNode debtors = api.get("/api/v1/finance/debtors", school.adminToken()).expect(200).data();
        assertThat(debtors.path("summary").path("students").asInt()).isEqualTo(2);
        assertThat(debtors.path("summary").path("totalOutstanding").decimalValue()).isEqualByComparingTo("780000");
        assertThat(debtors.path("debtors").path("content").get(0).path("studentId").asString()).isEqualTo(neema);
        assertThat(debtors.path("debtors").path("content").get(0).path("contactPhone").asString()).startsWith("+255");
        assertThat(debtors.path("summary").path("ageing").path("notDue").decimalValue()).isEqualByComparingTo("780000");
    }

    @Test
    void overpaymentBecomesCreditThatPaysTheNextInvoice() {
        form1Structure();
        String neema = fx.admit(classes.get("Form 1A"), "Neema", "Kweka", false, TestApi.randomPhone()[0]);
        JsonNode advance = fx.pay(neema, 200_000, "MPESA", "QWE123ABC");
        assertThat(advance.path("unallocatedAmount").decimalValue()).isEqualByComparingTo("200000");
        generate(terms.get(0));
        JsonNode invoice = invoicesOf(neema).get(0);
        assertThat(invoice.path("paidAmount").decimalValue()).isEqualByComparingTo("200000");
        assertThat(invoice.path("balance").decimalValue()).isEqualByComparingTo("350000");
        JsonNode fees = api.get("/api/v1/finance/students/" + neema + "/fees", school.adminToken()).expect(200).data();
        assertThat(fees.path("credit").decimalValue()).isEqualByComparingTo("0");
        assertThat(fees.path("balance").decimalValue()).isEqualByComparingTo("350000");
    }

    @Test
    void reversalNeedsASecondPersonAndRestoresTheBalance() {
        form1Structure();
        String neema = fx.admit(classes.get("Form 1A"), "Neema", "Massawe", false, TestApi.randomPhone()[0]);
        generate(terms.get(0));
        String accountantName = "acc" + school.code().toLowerCase();
        api.createUser(school.adminToken(), accountantName, "Hesabu2026x", null, "Accountant");
        String accountant = api.token(accountantName, "Hesabu2026x");
        JsonNode payment = new FeeFixtures(api, accountant).pay(neema, 550_000, "CASH", null);
        assertThat(invoicesOf(neema).get(0).path("status").asString()).isEqualTo("PAID");

        String paymentId = payment.path("id").asString();
        api.post("/api/v1/finance/payments/" + paymentId + "/reversal-requests", Map.of("reason", "x"), accountant).expect(400);
        JsonNode request = api.post("/api/v1/finance/payments/" + paymentId + "/reversal-requests",
                Map.of("reason", "Entered for the wrong student"), accountant).expect(201).data();
        api.post("/api/v1/finance/payments/" + paymentId + "/reversal-requests",
                Map.of("reason", "Entered for the wrong student"), accountant).expect(422);
        String requestId = request.path("id").asString();
        // the accountant cannot approve (no FINANCE_PAYMENT_REVERSE)
        api.post("/api/v1/finance/reversal-requests/" + requestId + "/approve", Map.of(), accountant).expect(403);
        JsonNode approved = api.post("/api/v1/finance/reversal-requests/" + requestId + "/approve",
                Map.of("note", "Checked the slip"), school.adminToken()).expect(200).data();
        assertThat(approved.path("status").asString()).isEqualTo("APPROVED");

        JsonNode reversed = api.get("/api/v1/finance/payments/" + paymentId, school.adminToken()).expect(200).data();
        assertThat(reversed.path("status").asString()).isEqualTo("REVERSED");
        assertThat(reversed.path("allocations")).isEmpty();
        assertThat(reversed.path("reversal").path("reason").asString()).isEqualTo("Entered for the wrong student");
        JsonNode invoice = invoicesOf(neema).get(0);
        assertThat(invoice.path("status").asString()).isEqualTo("ISSUED");
        assertThat(invoice.path("balance").decimalValue()).isEqualByComparingTo("550000");

        // the same person cannot request and approve
        JsonNode second = fx.pay(neema, 1_000, "CASH", null);
        String own = api.post("/api/v1/finance/payments/" + second.path("id").asString() + "/reversal-requests",
                Map.of("reason", "Typed the wrong amount"), school.adminToken()).expect(201).data().path("id").asString();
        api.post("/api/v1/finance/reversal-requests/" + own + "/approve", Map.of(), school.adminToken()).expect(422);
        api.post("/api/v1/finance/reversal-requests/" + own + "/reject", Map.of("note", "Amount is right"), accountant).expect(403);

        JsonNode audit = api.get("/api/v1/audit/activity-logs?action=REVERSE&entityId=" + paymentId, school.adminToken())
                .expect(200).body().path("content");
        assertThat(audit).hasSize(1);
    }

    @Test
    void signedCallbacksAreRecordedOnceAndBadSignaturesRejected() {
        form1Structure();
        String neema = fx.admit(classes.get("Form 1A"), "Neema", "Swai", false, TestApi.randomPhone()[0]);
        generate(terms.get(0));
        String control = api.get("/api/v1/finance/students/" + neema + "/fees", school.adminToken()).expect(200).data()
                .path("controlNumber").asString();
        String body = "{\"transactionId\":\"MP" + System.nanoTime() + "\",\"reference\":\"" + control
                + "\",\"amount\":\"300000\",\"phone\":\"0754111222\",\"payerName\":\"Mama Swai\",\"channel\":\"MPESA\",\"result\":\"SUCCESS\"}";
        String signature = WebhookSignatures.sign("test-webhook-secret", body);

        JsonNode recorded = webhook(body, signature, 200);
        assertThat(recorded.path("status").asString()).isEqualTo("RECORDED");
        assertThat(webhook(body, signature, 200).path("status").asString()).isEqualTo("DUPLICATE");
        webhook(body, "deadbeef", 401);
        webhook(body, null, 401);
        String unknown = body.replace(control, "NOPE0000001");
        webhook(unknown, WebhookSignatures.sign("test-webhook-secret", unknown), 422);
        String failed = body.replace("SUCCESS", "FAILED").replace("\"MP", "\"MQ");
        assertThat(webhook(failed, WebhookSignatures.sign("test-webhook-secret", failed), 200).path("status").asString()).isEqualTo("IGNORED");

        JsonNode payments = api.get("/api/v1/finance/payments?studentId=" + neema, school.adminToken()).expect(200).body().path("content");
        assertThat(payments).hasSize(1);
        assertThat(payments.get(0).path("automatic").asBoolean()).isTrue();
        assertThat(payments.get(0).path("methodName").asString()).isEqualTo("M-Pesa");
        assertThat(invoicesOf(neema).get(0).path("balance").decimalValue()).isEqualByComparingTo("250000");

        // a mobile money request through the development gateway is paid at once
        JsonNode push = api.post("/api/v1/finance/payments/mobile", Map.of("studentId", neema, "amount", 250_000,
                "phone", "0754111222", "methodCode", "AIRTEL"), school.adminToken()).expect(200).data();
        assertThat(push.path("status").asString()).isEqualTo("COMPLETED");
        assertThat(invoicesOf(neema).get(0).path("status").asString()).isEqualTo("PAID");
    }

    private JsonNode webhook(String body, String signature, int expected) {
        var request = MockMvcRequestBuilders.post("/api/v1/payments/webhooks/FAKE").contentType(MediaType.APPLICATION_JSON).content(body);
        if (signature != null) {
            request.header("X-Signature", signature);
        }
        return api.send(request, null, null, null).expect(expected).body();
    }

    @Test
    void structuresAreCopiedToANewYearAsDraftsAndOnlyDraftsChange() {
        String structureId = form1Structure();
        api.put("/api/v1/finance/structures/" + structureId, Map.of("academicYearId", yearId,
                "gradeLevelId", classes.get("grade:Form 1A"), "name", "Changed", "effectiveFrom", "2027-01-08",
                "items", List.of()), school.adminToken()).expect(422);
        String next = api.post("/api/v1/core/academic-years", Map.of("name", "2028", "startDate", "2028-01-07",
                "endDate", "2028-12-04"), school.adminToken()).expect(201).data().path("id").asString();
        api.post("/api/v1/core/academic-years/" + next + "/terms", Map.of("name", "Term 1", "termNumber", 1,
                "startDate", "2028-01-07", "endDate", "2028-06-05"), school.adminToken()).expect(201);
        JsonNode copies = api.post("/api/v1/finance/structures/copy", Map.of("fromAcademicYearId", yearId,
                "toAcademicYearId", next), school.adminToken()).expect(201).data();
        assertThat(copies).hasSize(1);
        JsonNode copy = copies.get(0);
        assertThat(copy.path("status").asString()).isEqualTo("DRAFT");
        assertThat(copy.path("name").asString()).isEqualTo("Form 1 fees 2028");
        // term 2 does not exist in 2028 yet: its fee is left out; annual and term-1 fees are copied
        assertThat(copy.path("items")).hasSize(4);
        assertThat(copy.path("total").decimalValue()).isEqualByComparingTo("930000");
        api.post("/api/v1/finance/structures/copy", Map.of("fromAcademicYearId", yearId, "toAcademicYearId", next),
                school.adminToken()).expect(422);
    }

    @Test
    void anotherSchoolCannotSeeOrPayThisSchoolsFees() {
        form1Structure();
        String neema = fx.admit(classes.get("Form 1A"), "Neema", "Temba", false, TestApi.randomPhone()[0]);
        generate(terms.get(0));
        String invoiceId = invoicesOf(neema).get(0).path("id").asString();
        String paymentId = fx.pay(neema, 1_000, "CASH", null).path("id").asString();

        TestApi.OnboardedSchool other = api.onboardSchool("Other");
        api.get("/api/v1/finance/invoices/" + invoiceId, other.adminToken()).expect(404);
        api.get("/api/v1/finance/payments/" + paymentId, other.adminToken()).expect(404);
        assertThat(api.get("/api/v1/finance/invoices", other.adminToken()).expect(200).body().path("content")).isEmpty();
        assertThat(api.get("/api/v1/finance/debtors", other.adminToken()).expect(200).data().path("summary").path("students").asInt()).isZero();
        new FeeFixtures(api, other.adminToken()).categories();
        api.post("/api/v1/finance/payments", Map.of("studentId", neema, "amount", 10,
                "paymentMethodId", new FeeFixtures(api, other.adminToken()).methodId("CASH")), other.adminToken()).expect(404);
        api.get("/api/v1/finance/students/" + neema + "/statement", other.adminToken()).expect(404);
    }
}
