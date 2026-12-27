package com.schoolmanagement.examinations.integration;

import com.schoolmanagement.communications.application.usecase.OutboxDispatcher;
import com.schoolmanagement.examinations.application.usecase.ExaminationEligibilityService;
import com.schoolmanagement.finance.application.usecase.PaymentPostingService;
import com.schoolmanagement.finance.domain.repository.PaymentMethodRepository;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.support.FeeFixtures;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.schoolmanagement.support.FeeFixtures.await;
import static com.schoolmanagement.support.FeeFixtures.item;
import static org.assertj.core.api.Assertions.assertThat;

/** Enrollment → invoice → payment → eligibility → examination number → SMS queued and sent. */
@IntegrationTest
class ExaminationNumberWorkflowIntegrationTest {

    @Autowired
    TestApi api;
    @Autowired
    OutboxDispatcher outbox;
    @Autowired
    PaymentPostingService posting;
    @Autowired
    PaymentMethodRepository methods;
    @Autowired
    ExaminationEligibilityService eligibility;

    TestApi.OnboardedSchool school;
    FeeFixtures fx;
    String yearId;
    String term1;
    Map<String, String> classes;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Exams");
        fx = new FeeFixtures(api, school.adminToken());
        yearId = fx.currentYear().path("id").asString();
        term1 = fx.terms().get(0);
        classes = fx.generateClasses(yearId);
        Map<String, String> categories = fx.categories();
        fx.activeStructure(yearId, classes.get("grade:Form 1A"), "Form 1 fees",
                List.of(item(categories.get("TUITION"), term1, 100_000)));
    }

    private String createExam(String name) {
        return api.post("/api/v1/examinations", Map.of("termId", term1, "name", name, "type", "TERMINAL",
                "startDate", "2027-05-10", "endDate", "2027-05-21"), school.adminToken()).expect(201).data().path("id").asString();
    }

    private JsonNode candidates(String examId, String filter) {
        return api.get("/api/v1/examinations/" + examId + "/candidates?filter=" + filter, school.adminToken()).expect(200)
                .body().path("content");
    }

    @Test
    void paymentClearsTheStudentIssuesTheNumberAndQueuesTheSms() {
        String[] phone = TestApi.randomPhone();
        String neema = fx.admit(classes.get("Form 1A"), "Neema", "Mushi", false, phone[0]);
        String baraka = fx.admit(classes.get("Form 1B"), "Baraka", "Lyimo", false, TestApi.randomPhone()[0]);
        api.post("/api/v1/finance/invoices/generate", Map.of("termId", term1), school.adminToken()).expect(200);

        String examId = createExam("Terminal Term 1");
        JsonNode exam = api.put("/api/v1/examinations/" + examId + "/clearance-rules", Map.of("rules", List.of(
                Map.of("gradeLevelId", classes.get("grade:Form 1A"), "minimumPercentPaid", 50, "includeArrears", true))),
                school.adminToken()).expect(200).data();
        assertThat(exam.path("clearanceRules")).hasSize(1);
        api.put("/api/v1/examinations/" + examId + "/status", Map.of("status", "REGISTRATION_OPEN"), school.adminToken()).expect(200);
        assertThat(candidates(examId, "WITH_NUMBER")).isEmpty();
        assertThat(candidates(examId, "WITHOUT_NUMBER")).hasSize(2);

        fx.pay(neema, 40_000, "CASH", null);  // 40% < 50%: not yet
        fx.pay(neema, 20_000, "CASH", null);  // 60%: cleared
        JsonNode issued = await(() -> {
            JsonNode list = candidates(examId, "WITH_NUMBER");
            return list.size() == 1 ? list.get(0) : null;
        }, "examination number");
        assertThat(issued.path("studentId").asString()).isEqualTo(neema);
        assertThat(issued.path("cleared").asBoolean()).isTrue();
        assertThat(issued.path("paidPercent").decimalValue()).isEqualByComparingTo("60");
        assertThat(issued.path("number").path("examinationNumber").asString())
                .isEqualTo(school.code().toUpperCase() + "-2027-T1-F1-0001");
        assertThat(issued.path("number").path("issuedVia").asString()).isEqualTo("AUTO_PAYMENT");

        // invoice, both payments and the exam number are queued for the guardian, then sent
        await(() -> messages(phone[1]).size() >= 4 ? true : null, "queued SMS");
        List<String> types = messages(phone[1]).stream().map(m -> m.path("type").asString()).toList();
        assertThat(types).contains("INVOICE_ISSUED", "PAYMENT_RECEIVED", "EXAM_NUMBER_ISSUED");
        assertThat(types.stream().filter("EXAM_NUMBER_ISSUED"::equals).count()).isEqualTo(1);
        JsonNode examSms = messages(phone[1]).stream().filter(m -> m.path("type").asString().equals("EXAM_NUMBER_ISSUED"))
                .findFirst().orElseThrow();
        assertThat(examSms.path("message").asString()).contains("Neema").contains("-2027-T1-F1-0001").contains("Terminal Term 1");
        assertThat(examSms.path("recipients").get(0).path("status").asString()).isEqualTo("QUEUED");
        var sent = TenantContext.callAsSchool(school.schoolId(), outbox::dispatchDue);
        assertThat(sent.sent()).isGreaterThanOrEqualTo(4);
        assertThat(messages(phone[1])).allSatisfy(m -> assertThat(m.path("recipients").get(0).path("status").asString()).isEqualTo("SENT"));

        // re-running the check changes nothing
        JsonNode rerun = api.post("/api/v1/examinations/" + examId + "/re-evaluate", null, school.adminToken()).expect(200).data();
        assertThat(rerun.path("issued").asInt()).isZero();
        assertThat(rerun.path("alreadyIssued").asInt()).isEqualTo(1);
        assertThat(rerun.path("notCleared").asInt()).isEqualTo(1);

        // Head Teacher override for Baraka; the Accountant may not
        String htName = "ht" + school.code().toLowerCase();
        api.createUser(school.adminToken(), htName, "Mwalimu2026x", null, "Head Teacher");
        String headTeacher = api.token(htName, "Mwalimu2026x");
        String accName = "acc" + school.code().toLowerCase();
        api.createUser(school.adminToken(), accName, "Hesabu2026x", null, "Accountant");
        String accountant = api.token(accName, "Hesabu2026x");
        api.post("/api/v1/examinations/" + examId + "/numbers/override", Map.of("studentId", baraka,
                "reason", "Sponsor letter received"), accountant).expect(403);
        api.post("/api/v1/examinations/" + examId + "/numbers/override", Map.of("studentId", baraka, "reason", "x"),
                headTeacher).expect(400);
        JsonNode override = api.post("/api/v1/examinations/" + examId + "/numbers/override", Map.of("studentId", baraka,
                "reason", "Sponsor letter received"), headTeacher).expect(201).data();
        assertThat(override.path("issuedVia").asString()).isEqualTo("MANUAL_OVERRIDE");
        assertThat(override.path("examinationNumber").asString()).endsWith("-F1-0002");
        api.post("/api/v1/examinations/" + examId + "/numbers/override", Map.of("studentId", baraka,
                "reason", "Sponsor letter received"), headTeacher).expect(422);
        JsonNode overrideAudit = api.get("/api/v1/audit/activity-logs?action=OVERRIDE&entityId=" + override.path("id").asString(),
                school.adminToken()).expect(200).body().path("content");
        assertThat(overrideAudit).hasSize(1);
    }

    @Test
    void aReversalFlagsTheNumberForReviewInsteadOfDeletingIt() {
        String neema = fx.admit(classes.get("Form 1A"), "Neema", "Kimaro", false, TestApi.randomPhone()[0]);
        api.post("/api/v1/finance/invoices/generate", Map.of("termId", term1), school.adminToken()).expect(200);
        String examId = createExam("Midterm");
        api.put("/api/v1/examinations/" + examId + "/status", Map.of("status", "REGISTRATION_OPEN"), school.adminToken()).expect(200);
        JsonNode payment = fx.pay(neema, 100_000, "BANK", "CRDB-" + System.nanoTime());
        await(() -> candidates(examId, "WITH_NUMBER").size() == 1 ? true : null, "number after payment");

        String accName = "acc" + school.code().toLowerCase();
        api.createUser(school.adminToken(), accName, "Hesabu2026x", null, "Accountant");
        String accountant = api.token(accName, "Hesabu2026x");
        String requestId = api.post("/api/v1/finance/payments/" + payment.path("id").asString() + "/reversal-requests",
                Map.of("reason", "Cheque bounced"), accountant).expect(201).data().path("id").asString();
        api.post("/api/v1/finance/reversal-requests/" + requestId + "/approve", Map.of(), school.adminToken()).expect(200);

        JsonNode flagged = await(() -> {
            JsonNode list = candidates(examId, "REVIEW");
            return list.size() == 1 ? list.get(0) : null;
        }, "review flag");
        assertThat(flagged.path("number").path("status").asString()).isEqualTo("ACTIVE");
        assertThat(flagged.path("number").path("reviewReason").asString()).contains("reversed");
        JsonNode queue = api.get("/api/v1/examinations/numbers/review", school.adminToken()).expect(200).data();
        assertThat(queue).hasSize(1);
        String numberId = queue.get(0).path("id").asString();

        api.put("/api/v1/examinations/numbers/" + numberId + "/review", Map.of("decision", "CANCEL"), school.adminToken()).expect(422);
        JsonNode cancelled = api.put("/api/v1/examinations/numbers/" + numberId + "/review",
                Map.of("decision", "CANCEL", "reason", "Fees not paid after the bounced cheque"), school.adminToken()).expect(200).data();
        assertThat(cancelled.path("status").asString()).isEqualTo("CANCELLED");
        assertThat(cancelled.path("reviewRequired").asBoolean()).isFalse();
        assertThat(candidates(examId, "WITH_NUMBER")).isEmpty();
    }

    @Test
    void concurrentPaymentsNeverDuplicateNumbers() throws Exception {
        int count = 8;
        List<UUID> studentIds = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            studentIds.add(UUID.fromString(fx.admit(classes.get(i % 2 == 0 ? "Form 1A" : "Form 1B"), "Mwanafunzi" + (char) ('A' + i),
                    "Concurrent", false, TestApi.randomPhone()[0])));
        }
        api.post("/api/v1/finance/invoices/generate", Map.of("termId", term1), school.adminToken()).expect(200);
        String examId = createExam("Annual");
        api.put("/api/v1/examinations/" + examId + "/status", Map.of("status", "REGISTRATION_OPEN"), school.adminToken()).expect(200);

        var cash = methods.findByCode("CASH").orElseThrow();
        ExecutorService pool = Executors.newFixedThreadPool(count);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (UUID student : studentIds) {
            futures.add(pool.submit((Callable<Object>) () -> {
                start.await();
                return TenantContext.callAsSchool(school.schoolId(), () -> posting.post(new PaymentPostingService.NewPayment(
                        student, Money.of(100_000), cash, "CASH-C-" + student, OffsetDateTime.now(), null, null, null)));
            }));
        }
        start.countDown();
        for (Future<?> f : futures) {
            f.get();
        }
        // and the same student checked by several threads at once still gets one number
        UUID extra = UUID.fromString(fx.admit(classes.get("Form 1A"), "Pili", "Mara", false, TestApi.randomPhone()[0]));
        api.post("/api/v1/finance/invoices/generate", Map.of("termId", term1, "studentId", extra.toString()), school.adminToken()).expect(200);
        api.post("/api/v1/finance/payments", Map.of("studentId", extra.toString(), "amount", 100_000,
                "paymentMethodId", fx.methodId("CASH")), school.adminToken()).expect(201);
        CountDownLatch again = new CountDownLatch(1);
        List<Future<?>> checks = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            checks.add(pool.submit((Callable<Object>) () -> {
                again.await();
                return TenantContext.callAsSchool(school.schoolId(), () -> eligibility.evaluateStudent(extra));
            }));
        }
        again.countDown();
        for (Future<?> f : checks) {
            f.get();
        }
        pool.shutdown();

        JsonNode withNumbers = await(() -> {
            JsonNode list = candidates(examId, "WITH_NUMBER");
            return list.size() == count + 1 ? list : null;
        }, "all numbers");
        Set<String> numbers = new HashSet<>();
        withNumbers.forEach(c -> numbers.add(c.path("number").path("examinationNumber").asString()));
        assertThat(numbers).hasSize(count + 1);
        Set<String> expected = new HashSet<>();
        for (int i = 1; i <= count + 1; i++) {
            expected.add(school.code().toUpperCase() + "-2027-T1-F1-" + String.format("%04d", i));
        }
        assertThat(numbers).isEqualTo(expected);
    }

    private List<JsonNode> messages(String phoneE164) {
        List<JsonNode> result = new ArrayList<>();
        String masked = phoneE164.substring(0, 6) + "***" + phoneE164.substring(phoneE164.length() - 3);
        api.get("/api/v1/communications/messages?size=100", school.adminToken()).expect(200).body().path("content").forEach(m -> {
            if (m.path("recipients").get(0).path("phone").asString().equals(masked)) {
                result.add(m);
            }
        });
        return result;
    }
}
