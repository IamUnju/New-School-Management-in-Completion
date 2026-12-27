package com.schoolmanagement.examinations.integration;

import com.schoolmanagement.support.FeeFixtures;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.schoolmanagement.support.FeeFixtures.await;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Teacher marks (own subjects only, DRAFT → SUBMIT) → examination papers for students with examination numbers →
 * result computation (weights, grades, positions) → rejection and approval → publication → SMS, report card PDFs and
 * the broadsheet.
 */
@IntegrationTest
class ResultsWorkflowIntegrationTest {

    @Autowired
    TestApi api;

    TestApi.OnboardedSchool school;
    FeeFixtures fx;
    String admin;
    String yearId;
    String term1;
    Map<String, String> classes;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Results");
        admin = school.adminToken();
        fx = new FeeFixtures(api, admin);
        yearId = fx.currentYear().path("id").asString();
        term1 = fx.terms().get(0);
        classes = fx.generateClasses(yearId);
        api.awaitAcademicDefaults(admin);
        api.post("/api/v1/academics/class-subjects/generate", Map.of("academicYearId", yearId), admin).expect(201);
        await(() -> api.get("/api/v1/examinations/grading/systems", admin).expect(200).data().size() == 4 ? true : null,
                "grading defaults");
    }

    private String classSubject(String className, String subjectCode) {
        for (JsonNode cs : api.get("/api/v1/academics/class-subjects?academicYearId=" + yearId + "&classId=" + classes.get(className),
                admin).expect(200).data()) {
            if (cs.path("subjectCode").asString().equals(subjectCode)) {
                return cs.path("id").asString();
            }
        }
        throw new IllegalStateException("No " + subjectCode + " in " + className);
    }

    private String type(String code) {
        for (JsonNode t : api.get("/api/v1/examinations/grading/assessment-types", admin).expect(200).data()) {
            if (t.path("code").asString().equals(code)) {
                return t.path("id").asString();
            }
        }
        throw new IllegalStateException("No assessment type " + code);
    }

    private static Map<String, Object> assessment(String classSubjectId, String termId, String typeId, String title, int max,
                                                  boolean submissions) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("classSubjectId", classSubjectId);
        body.put("termId", termId);
        body.put("assessmentTypeId", typeId);
        body.put("title", title);
        body.put("maximumMarks", max);
        body.put("assessmentDate", "2027-03-01");
        if (submissions) {
            body.put("dueDate", "2027-12-31");
            body.put("instructions", "Answer all questions.");
        }
        body.put("acceptsSubmissions", submissions);
        return body;
    }

    private static Map<String, Object> mark(String studentId, String status, Object marks) {
        Map<String, Object> m = new HashMap<>();
        m.put("studentId", studentId);
        m.put("status", status);
        m.put("marks", marks);
        return m;
    }

    private String paper(String examId, String classSubjectId) {
        for (JsonNode a : api.get("/api/v1/assessments?termId=" + term1 + "&classSubjectId=" + classSubjectId, admin).expect(200).data()) {
            if (examId.equals(a.path("examinationId").asString())) {
                return a.path("id").asString();
            }
        }
        throw new IllegalStateException("No paper");
    }

    private void enterAndSubmit(String assessmentId, String token, List<Map<String, Object>> marks) {
        api.put("/api/v1/assessments/" + assessmentId + "/marks", Map.of("marks", marks), token).expect(200);
        api.post("/api/v1/assessments/" + assessmentId + "/marks/submit", null, token).expect(200);
    }

    private MvcResult download(String path) {
        return api.raw(MockMvcRequestBuilders.get(path), admin);
    }

    @Test
    void marksBecomeApprovedPublishedResultsWithReportCards() throws Exception {
        String[] ashaPhone = TestApi.randomPhone();
        String asha = fx.admit(classes.get("Form 1A"), "Asha", "Juma", false, ashaPhone[0]);
        String baraka = fx.admit(classes.get("Form 1A"), "Baraka", "Mollel", false, TestApi.randomPhone()[0]);
        String chausiku = fx.admit(classes.get("Form 1A"), "Chausiku", "Ally", false, TestApi.randomPhone()[0]);
        String daudi = fx.admit(classes.get("Form 1B"), "Daudi", "Swai", false, TestApi.randomPhone()[0]);
        String maths1A = classSubject("Form 1A", "BMA");
        String english1A = classSubject("Form 1A", "ENG");

        // a teacher assigned to Form 1A mathematics
        String employee = api.createTeacher(admin, "Rehema", "Nyerere", 30);
        api.post("/api/v1/academics/teacher-assignments", Map.of("classSubjectId", maths1A, "employeeId", employee), admin).expect(200);
        String teacher = api.teacherLogin(admin, employee, "rehema" + school.code().toLowerCase());
        JsonNode teaching = api.get("/api/v1/assessments/teaching?termId=" + term1, teacher).expect(200).data();
        assertThat(teaching).hasSize(1);
        assertThat(teaching.get(0).path("subjectCode").asString()).isEqualTo("BMA");
        assertThat(teaching.get(0).path("mine").asBoolean()).isTrue();

        // continuous assessment: a test out of 50, own subject only
        api.post("/api/v1/assessments", assessment(english1A, term1, type("TEST"), "English test", 50, false), teacher).expect(403);
        api.post("/api/v1/assessments", assessment(maths1A, term1, type("TERMINAL"), "Not a paper", 100, false), teacher).expect(422);
        String test = api.post("/api/v1/assessments", assessment(maths1A, term1, type("TEST"), "Algebra test", 50, false), teacher)
                .expect(201).data().path("id").asString();
        JsonNode sheet = api.get("/api/v1/assessments/" + test + "/marks", teacher).expect(200).data();
        assertThat(sheet.path("rows")).hasSize(3);
        assertThat(sheet.path("editable").asBoolean()).isTrue();
        assertThat(sheet.path("gradingType").asString()).isEqualTo("PERCENTAGE");
        assertThat(api.put("/api/v1/assessments/" + test + "/marks", Map.of("marks", List.of(mark(asha, "DRAFT", 51))), teacher)
                .expect(422).body().path("code").asString()).isEqualTo("MARKS_OUT_OF_RANGE");
        api.put("/api/v1/assessments/" + test + "/marks", Map.of("marks", List.of(mark(asha, "DRAFT", 45), mark(baraka, "DRAFT", 30))),
                teacher).expect(200);
        assertThat(api.post("/api/v1/assessments/" + test + "/marks/submit", null, teacher).expect(422).body().path("code").asString())
                .isEqualTo("MARKS_MISSING");
        enterAndSubmit(test, teacher, List.of(mark(chausiku, "ABSENT", null)));
        sheet = api.get("/api/v1/assessments/" + test + "/marks", teacher).expect(200).data();
        assertThat(sheet.path("lockReason").asString()).isEqualTo("SUBMITTED");
        assertThat(sheet.path("rows").findValuesAsString("status")).containsOnly("SUBMITTED", "ABSENT");
        api.put("/api/v1/assessments/" + test + "/marks", Map.of("marks", List.of(mark(asha, "DRAFT", 40))), teacher).expect(422);
        api.post("/api/v1/assessments/" + test + "/marks/reopen", null, teacher).expect(403);
        api.post("/api/v1/assessments/" + test + "/marks/reopen", null, admin).expect(200);
        enterAndSubmit(test, teacher, List.of(mark(asha, "DRAFT", 45)));

        // the examination: subjects, papers, schedule, numbers
        String examId = api.post("/api/v1/examinations", Map.of("termId", term1, "name", "Terminal 2027", "type", "TERMINAL",
                "startDate", "2027-05-10", "endDate", "2027-05-21"), admin).expect(201).data().path("id").asString();
        String bma = subjectId("BMA");
        String eng = subjectId("ENG");
        JsonNode subjects = api.put("/api/v1/examinations/" + examId + "/subjects", Map.of("subjects", List.of(
                Map.of("subjectId", bma, "maximumMarks", 100, "passMarks", 30),
                Map.of("subjectId", eng, "maximumMarks", 100))), admin).expect(200).data();
        assertThat(subjects).hasSize(2);
        JsonNode papers = api.post("/api/v1/examinations/" + examId + "/papers", null, admin).expect(200).data();
        assertThat(papers.path("created").asInt()).isGreaterThanOrEqualTo(4);
        assertThat(api.post("/api/v1/examinations/" + examId + "/papers", null, admin).expect(200).data().path("created").asInt()).isZero();
        String bmaSubjectRow = subjects.get(0).path("subjectId").asString().equals(bma) ? subjects.get(0).path("id").asString()
                : subjects.get(1).path("id").asString();
        api.post("/api/v1/examinations/" + examId + "/schedule", Map.of("examinationSubjectId", bmaSubjectRow,
                "classId", classes.get("Form 1A"), "date", "2027-05-11", "startTime", "08:00", "endTime", "10:30"), admin).expect(201);
        String engSubjectRow = subjects.get(0).path("id").asString().equals(bmaSubjectRow) ? subjects.get(1).path("id").asString()
                : subjects.get(0).path("id").asString();
        assertThat(api.post("/api/v1/examinations/" + examId + "/schedule", Map.of("examinationSubjectId", engSubjectRow,
                "classId", classes.get("Form 1A"), "date", "2027-05-11", "startTime", "10:00", "endTime", "12:00"), admin)
                .expect(422).body().path("code").asString()).isEqualTo("CLASS_CLASH");
        // fees are owed, so nobody is cleared automatically: three students get numbers by override, Chausiku none
        fx.activeStructure(yearId, classes.get("grade:Form 1A"), "Form 1 fees",
                List.of(FeeFixtures.item(fx.categories().get("TUITION"), term1, 100_000)));
        api.post("/api/v1/finance/invoices/generate", Map.of("termId", term1), admin).expect(200);
        api.put("/api/v1/examinations/" + examId + "/status", Map.of("status", "REGISTRATION_OPEN"), admin).expect(200);
        for (String student : List.of(asha, baraka, daudi)) {
            api.post("/api/v1/examinations/" + examId + "/numbers/override", Map.of("studentId", student,
                    "reason", "Fees agreed with the school board"), admin).expect(201);
        }

        // main-examination papers: only students with an examination number
        String mathsPaper = paper(examId, maths1A);
        JsonNode paperSheet = api.get("/api/v1/assessments/" + mathsPaper + "/marks", teacher).expect(200).data();
        for (JsonNode row : paperSheet.path("rows")) {
            assertThat(row.path("eligible").asBoolean()).isEqualTo(!row.path("studentId").asString().equals(chausiku));
        }
        assertThat(api.put("/api/v1/assessments/" + mathsPaper + "/marks", Map.of("marks", List.of(mark(chausiku, "DRAFT", 50))),
                teacher).expect(422).body().path("code").asString()).isEqualTo("NO_EXAMINATION_NUMBER");
        enterAndSubmit(mathsPaper, teacher, List.of(mark(asha, "DRAFT", 80), mark(baraka, "DRAFT", 70)));
        enterAndSubmit(paper(examId, english1A), admin, List.of(mark(asha, "DRAFT", 70), mark(baraka, "DRAFT", 80)));
        enterAndSubmit(paper(examId, classSubject("Form 1B", "BMA")), admin, List.of(mark(daudi, "DRAFT", 50)));
        enterAndSubmit(paper(examId, classSubject("Form 1B", "ENG")), admin, List.of(mark(daudi, "DRAFT", 75)));

        // compute: only while in progress or marking
        api.post("/api/v1/examinations/" + examId + "/results/compute", null, admin).expect(422);
        api.put("/api/v1/examinations/" + examId + "/status", Map.of("status", "IN_PROGRESS"), admin).expect(200);
        api.put("/api/v1/examinations/" + examId + "/status", Map.of("status", "MARKING"), admin).expect(200);
        api.put("/api/v1/examinations/" + examId + "/status", Map.of("status", "RESULTS_PUBLISHED"), admin).expect(422);
        api.post("/api/v1/examinations/" + examId + "/results/compute", null, teacher).expect(403);
        JsonNode computed = api.post("/api/v1/examinations/" + examId + "/results/compute", null, admin).expect(200).data();
        assertThat(computed.path("reportCards").asInt()).isEqualTo(3);
        assertThat(computed.path("subjectResults").asInt()).isEqualTo(6);

        JsonNode board = api.get("/api/v1/examinations/" + examId + "/results/classes/" + classes.get("Form 1A"), admin).expect(200).data();
        assertThat(board.path("rows")).hasSize(2);
        JsonNode first = board.path("rows").get(0);
        JsonNode second = board.path("rows").get(1);
        assertThat(first.path("studentId").asString()).isEqualTo(asha);
        // maths: test 90 % × 20 + paper 80 % × 50 over 70 = 82.86 (A); English 70 (B); average 76.43
        assertThat(first.path("cells").path(bma).path("percentage").decimalValue()).isEqualByComparingTo("82.86");
        assertThat(first.path("cells").path(bma).path("grade").asString()).isEqualTo("A");
        assertThat(first.path("cells").path(bma).path("position").asInt()).isEqualTo(1);
        assertThat(first.path("cells").path(eng).path("grade").asString()).isEqualTo("B");
        assertThat(first.path("cells").path(eng).path("position").asInt()).isEqualTo(2);
        assertThat(first.path("average").decimalValue()).isEqualByComparingTo("76.43");
        assertThat(first.path("grade").asString()).isEqualTo("A");
        assertThat(first.hasNonNull("division")).isFalse(); // fewer than seven subjects
        assertThat(first.path("position").asInt()).isEqualTo(1);
        assertThat(first.path("gradeLevelPosition").asInt()).isEqualTo(1);
        // Baraka: maths (60 × 20 + 70 × 50) / 70 = 67.14, English 80 → 73.57
        assertThat(second.path("average").decimalValue()).isEqualByComparingTo("73.57");
        assertThat(second.path("position").asInt()).isEqualTo(2);
        assertThat(board.path("status").asString()).isEqualTo("DRAFT");
        JsonNode daudiRow = api.get("/api/v1/examinations/" + examId + "/results/classes/" + classes.get("Form 1B"), admin)
                .expect(200).data().path("rows").get(0);
        assertThat(daudiRow.path("average").decimalValue()).isEqualByComparingTo("62.50");
        assertThat(daudiRow.path("position").asInt()).isEqualTo(1);
        assertThat(daudiRow.path("gradeLevelPosition").asInt()).isEqualTo(3);

        // comments: the subject teacher on their own subject, not as class teacher
        String ashaCard = first.path("reportCardId").asString();
        api.put("/api/v1/report-cards/" + ashaCard + "/comments", Map.of("type", "SUBJECT_TEACHER", "subjectId", bma,
                "text", "Excellent algebra"), teacher).expect(200);
        api.put("/api/v1/report-cards/" + ashaCard + "/comments", Map.of("type", "CLASS_TEACHER", "text", "Good term"), teacher).expect(403);
        api.put("/api/v1/report-cards/" + ashaCard + "/comments", Map.of("type", "HEAD_TEACHER", "text", "Keep it up"), admin).expect(200);
        JsonNode card = api.get("/api/v1/report-cards/" + ashaCard, admin).expect(200).data();
        assertThat(card.path("comments")).hasSize(2);
        assertThat(card.path("subjectLines")).hasSize(2);
        assertThat(card.path("classSize").asInt()).isEqualTo(2);
        assertThat(card.path("gradeLevelSize").asInt()).isEqualTo(3);

        // approval: rejected classes are recomputed before approval; publish needs every class approved
        api.post("/api/v1/examinations/" + examId + "/results/publish", null, admin).expect(422);
        api.post("/api/v1/examinations/" + examId + "/results/classes/" + classes.get("Form 1A") + "/approve", null, teacher).expect(403);
        api.post("/api/v1/examinations/" + examId + "/results/classes/" + classes.get("Form 1A") + "/reject",
                Map.of("reason", "Check the English marks"), admin).expect(200);
        api.post("/api/v1/examinations/" + examId + "/results/classes/" + classes.get("Form 1A") + "/approve", null, admin).expect(422);
        api.post("/api/v1/examinations/" + examId + "/results/compute", null, admin).expect(200);
        api.post("/api/v1/examinations/" + examId + "/results/classes/" + classes.get("Form 1A") + "/approve", null, admin).expect(200);
        JsonNode overview = api.post("/api/v1/examinations/" + examId + "/results/classes/" + classes.get("Form 1B") + "/approve",
                null, admin).expect(200).data();
        assertThat(overview.path("canPublish").asBoolean()).isTrue();

        // portals: approved but not yet published results are invisible to the student and their family
        String ashaLogin = "asha" + school.code().toLowerCase();
        api.post("/api/v1/students/" + asha + "/portal-account", Map.of("username", ashaLogin, "password", "Mwanafunzi2026"),
                admin).expect(201);
        String ashaToken = api.token(ashaLogin, "Mwanafunzi2026");
        assertThat(api.get("/api/v1/portal/students/" + asha + "/report-cards", ashaToken).expect(200).data()).isEmpty();
        assertThat(api.raw(MockMvcRequestBuilders.get("/api/v1/portal/students/" + asha + "/report-cards/" + ashaCard + "/pdf"),
                ashaToken).getResponse().getStatus()).isEqualTo(404);
        assertThat(api.get("/api/v1/portal/students/" + asha + "/overview", ashaToken).expect(200).data()
                .path("examNumbers").findValuesAsString("number")).hasSize(1);
        // publication goes through the RESULT_PUBLICATION workflow: the Head Teacher decides it
        overview = api.post("/api/v1/examinations/" + examId + "/results/publish", null, admin).expect(200).data();
        assertThat(overview.path("examinationStatus").asString()).isEqualTo("MARKING");
        assertThat(overview.path("publicationPending").asBoolean()).isTrue();
        assertThat(overview.path("publicationWaitingFor").asString()).isEqualTo("Head Teacher");
        assertThat(api.get("/api/v1/approvals/inbox", admin).expect(200).data()).isEmpty();
        String htName = "ht" + school.code().toLowerCase();
        api.createUser(admin, htName, "Mwalimu2026x", null, "Head Teacher");
        String headTeacher = api.token(htName, "Mwalimu2026x");
        JsonNode inbox = api.get("/api/v1/approvals/inbox", headTeacher).expect(200).data();
        assertThat(inbox).hasSize(1);
        assertThat(inbox.get(0).path("workflowName").asString()).isEqualTo("RESULT_PUBLICATION");
        api.post("/api/v1/approvals/" + inbox.get(0).path("id").asString() + "/approve", Map.of("comment", "Checked"), headTeacher)
                .expect(200);
        overview = api.get("/api/v1/examinations/" + examId + "/results", admin).expect(200).data();
        assertThat(overview.path("examinationStatus").asString()).isEqualTo("RESULTS_PUBLISHED");
        assertThat(overview.path("classes").findValuesAsString("status")).containsOnly("PUBLISHED", "NONE").contains("PUBLISHED");

        // published results are frozen
        api.post("/api/v1/examinations/" + examId + "/results/compute", null, admin).expect(422);
        assertThat(api.put("/api/v1/assessments/" + mathsPaper + "/marks", Map.of("marks", List.of(mark(asha, "DRAFT", 10))), admin)
                .expect(422).body().path("code").asString()).isEqualTo("RESULTS_PUBLISHED");
        api.put("/api/v1/report-cards/" + ashaCard + "/comments", Map.of("type", "HEAD_TEACHER", "text", "Late"), admin).expect(422);

        // SMS to the guardian, history, documents, audit
        JsonNode sms = await(() -> {
            for (JsonNode m : api.get("/api/v1/communications/messages?size=100", admin).expect(200).body().path("content")) {
                if (m.path("type").asString().equals("RESULTS_PUBLISHED") && m.path("message").asString().contains("Asha")) {
                    return m;
                }
            }
            return null;
        }, "results SMS");
        assertThat(sms.path("message").asString()).contains("Terminal 2027").contains("76.43").contains("1/2");
        assertThat(api.get("/api/v1/examinations/students/" + asha + "/report-cards", admin).expect(200).data()).hasSize(1);
        // portals after publication: the card, its PDF and the trend point; never another student's card
        JsonNode portalCards = api.get("/api/v1/portal/students/" + asha + "/report-cards", ashaToken).expect(200).data();
        assertThat(portalCards).hasSize(1);
        assertThat(portalCards.get(0).path("subjectLines")).hasSize(2);
        MvcResult portalPdf = api.raw(MockMvcRequestBuilders.get("/api/v1/portal/students/" + asha + "/report-cards/" + ashaCard
                + "/pdf"), ashaToken);
        assertThat(portalPdf.getResponse().getStatus()).isEqualTo(200);
        assertThat(new String(portalPdf.getResponse().getContentAsByteArray(), 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
        JsonNode trend = api.get("/api/v1/portal/students/" + asha + "/overview", ashaToken).expect(200).data().path("results");
        assertThat(trend).hasSize(1);
        assertThat(trend.get(0).path("average").decimalValue()).isEqualByComparingTo("76.43");
        assertThat(trend.get(0).path("termName").asString()).isEqualTo("Term 1");
        api.get("/api/v1/portal/students/" + baraka + "/report-cards", ashaToken).expect(403);
        MvcResult pdf = download("/api/v1/report-cards/" + ashaCard + "/pdf");
        assertThat(pdf.getResponse().getStatus()).isEqualTo(200);
        assertThat(new String(pdf.getResponse().getContentAsByteArray(), 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
        MvcResult classPdf = download("/api/v1/examinations/" + examId + "/results/classes/" + classes.get("Form 1A") + "/report-cards.pdf");
        assertThat(classPdf.getResponse().getContentAsByteArray().length).isGreaterThan(1000);
        MvcResult excel = download("/api/v1/examinations/" + examId + "/results/classes/" + classes.get("Form 1A") + "/broadsheet.xlsx");
        assertThat(new String(excel.getResponse().getContentAsByteArray(), 0, 2, StandardCharsets.ISO_8859_1)).isEqualTo("PK");
        assertThat(api.get("/api/v1/audit/activity-logs?action=PUBLISH&entityId=" + examId, admin).expect(200).body()
                .path("content")).hasSize(1);
    }

    @Test
    void studentsTurnInAssignmentsOnlineAndTeachersDownloadThem() throws Exception {
        api.post("/api/v1/core/terms/" + term1 + "/activate", null, admin);
        JsonNode admitted = api.get("/api/v1/students/" + fx.admit(classes.get("Form 2A"), "Zuhura", "Salim", false,
                TestApi.randomPhone()[0]), admin).expect(200).data();
        String studentId = admitted.path("id").asString();
        String other = fx.admit(classes.get("Form 2B"), "Yusuf", "Ali", false, TestApi.randomPhone()[0]);
        String username = "zuhura" + school.code().toLowerCase();
        api.post("/api/v1/students/" + studentId + "/portal-account", Map.of("username", username, "password", "Mwanafunzi2026"),
                admin).expect(201);
        String student = api.token(username, "Mwanafunzi2026");
        api.post("/api/v1/students/" + other + "/portal-account", Map.of("username", "yusuf" + school.code().toLowerCase(),
                "password", "Mwanafunzi2026"), admin).expect(201);
        String otherStudent = api.token("yusuf" + school.code().toLowerCase(), "Mwanafunzi2026");

        String biology = classSubject("Form 2A", "BIO");
        String assignment = api.post("/api/v1/assessments", assessment(biology, term1, type("ASSIGNMENT"), "Cells essay", 20, true),
                admin).expect(201).data().path("id").asString();
        api.upload("POST", "/api/v1/assessments/" + assignment + "/attachment", "questions.pdf", "application/pdf",
                "%PDF-1.4 questions".getBytes(StandardCharsets.UTF_8), null, admin).expect(200);
        assertThat(api.get("/api/v1/my/assignments", student).expect(200).data()).isEmpty(); // still a draft
        api.post("/api/v1/assessments/" + assignment + "/publish", null, admin).expect(200);

        JsonNode mine = api.get("/api/v1/my/assignments", student).expect(200).data();
        assertThat(mine).hasSize(1);
        assertThat(mine.get(0).path("open").asBoolean()).isTrue();
        assertThat(mine.get(0).path("attachmentName").asString()).isEqualTo("questions.pdf");
        assertThat(api.get("/api/v1/my/assignments", otherStudent).expect(200).data()).isEmpty();
        api.upload("POST", "/api/v1/my/assignments/" + assignment + "/submission", "essay.pdf", "application/pdf",
                "%PDF-1.4 essay".getBytes(StandardCharsets.UTF_8), null, otherStudent).expect(404);
        api.upload("POST", "/api/v1/my/assignments/" + assignment + "/submission", "essay.exe", "application/octet-stream",
                new byte[]{1, 2}, null, student).expect(422);
        JsonNode turnedIn = api.upload("POST", "/api/v1/my/assignments/" + assignment + "/submission", "essay.pdf", "application/pdf",
                "%PDF-1.4 essay".getBytes(StandardCharsets.UTF_8), null, student).expect(200).data();
        assertThat(turnedIn.path("submissionName").asString()).isEqualTo("essay.pdf");
        assertThat(turnedIn.hasNonNull("turnedInAt")).isTrue();
        api.get("/api/v1/assessments?termId=" + term1, student).expect(403);

        JsonNode listed = api.get("/api/v1/assessments/" + assignment, admin).expect(200).data();
        assertThat(listed.path("submissions").asInt()).isEqualTo(1);
        MvcResult file = download("/api/v1/assessments/" + assignment + "/submissions/" + studentId);
        assertThat(file.getResponse().getStatus()).isEqualTo(200);
        assertThat(file.getResponse().getContentAsString()).isEqualTo("%PDF-1.4 essay");

        // marking closes submissions; the student then sees the mark
        enterAndSubmit(assignment, admin, List.of(mark(studentId, "DRAFT", 15)));
        JsonNode marked = api.get("/api/v1/my/assignments", student).expect(200).data().get(0);
        assertThat(marked.path("open").asBoolean()).isFalse();
        assertThat(marked.path("marks").decimalValue()).isEqualByComparingTo("15");
    }

    @Test
    void gradingIsConfigurableData() {
        JsonNode systems = api.get("/api/v1/examinations/grading/systems", admin).expect(200).data();
        Map<String, JsonNode> byLevel = new HashMap<>();
        systems.forEach(s -> byLevel.put(s.path("levelCode").asString(), s));
        assertThat(byLevel).containsKeys("PRE_PRIMARY", "PRIMARY", "O_LEVEL", "A_LEVEL");
        JsonNode oLevel = byLevel.get("O_LEVEL");
        assertThat(oLevel.path("bestNSubjects").asInt()).isEqualTo(7);
        assertThat(oLevel.path("lowerPointsBetter").asBoolean()).isTrue();
        assertThat(oLevel.path("divisions")).hasSize(5);
        assertThat(byLevel.get("PRE_PRIMARY").path("gradingType").asString()).isEqualTo("COMPETENCY");
        assertThat(byLevel.get("PRE_PRIMARY").path("usesPositions").asBoolean()).isFalse();

        // defaults are idempotent
        JsonNode again = api.post("/api/v1/examinations/grading/defaults", null, admin).expect(200).data();
        assertThat(again.path("gradingSystemsCreated").asInt()).isZero();
        assertThat(again.path("assessmentTypesCreated").asInt()).isZero();

        // a school changes its O-Level bands; overlaps are refused
        List<Map<String, Object>> grades = new ArrayList<>();
        grades.add(Map.of("minimumPercentage", 80, "maximumPercentage", 100, "grade", "A", "points", 1));
        grades.add(Map.of("minimumPercentage", 0, "maximumPercentage", 80, "grade", "F", "points", 5));
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("name", "O-Level (school)");
        request.put("bestNSubjects", 7);
        request.put("usesPositions", true);
        request.put("grades", grades);
        request.put("divisions", List.of());
        String id = oLevel.path("id").asString();
        assertThat(api.put("/api/v1/examinations/grading/systems/" + id, request, admin).expect(422).body().path("code").asString())
                .isEqualTo("OVERLAPPING_GRADES");
        grades.set(1, Map.of("minimumPercentage", 0, "maximumPercentage", 79.99, "grade", "F", "points", 5));
        JsonNode changed = api.put("/api/v1/examinations/grading/systems/" + id, request, admin).expect(200).data();
        assertThat(changed.path("grades")).hasSize(2);
        assertThat(changed.path("name").asString()).isEqualTo("O-Level (school)");

        // weights per education level
        String test = type("TEST");
        Map<String, Object> typeRequest = new LinkedHashMap<>();
        typeRequest.put("code", "TEST");
        typeRequest.put("name", "Class test");
        typeRequest.put("defaultWeight", 15);
        typeRequest.put("mainExamination", false);
        typeRequest.put("levelWeights", List.of(Map.of("levelId", oLevel.path("levelId").asString(), "weight", 30)));
        JsonNode updated = api.put("/api/v1/examinations/grading/assessment-types/" + test, typeRequest, admin).expect(200).data();
        for (JsonNode w : updated.path("levelWeights")) {
            if (w.path("levelId").asString().equals(oLevel.path("levelId").asString())) {
                assertThat(w.path("effectiveWeight").decimalValue()).isEqualByComparingTo("30");
            } else {
                assertThat(w.path("effectiveWeight").decimalValue()).isEqualByComparingTo("15");
            }
        }
        typeRequest.put("code", "QUIZ");
        api.post("/api/v1/examinations/grading/assessment-types", typeRequest, admin).expect(201);
        api.post("/api/v1/examinations/grading/assessment-types", typeRequest, admin).expect(422);

        // another school never sees or changes these
        TestApi.OnboardedSchool other = api.onboardSchool("Other");
        api.put("/api/v1/examinations/grading/systems/" + id, request, other.adminToken()).expect(404);
    }

    private String subjectId(String code) {
        for (JsonNode s : api.get("/api/v1/academics/subjects", admin).expect(200).data()) {
            if (s.path("code").asString().equals(code)) {
                return s.path("id").asString();
            }
        }
        throw new IllegalStateException("No subject " + code);
    }
}
