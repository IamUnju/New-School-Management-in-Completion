package com.schoolmanagement.students.integration;

import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class StudentRecordsIntegrationTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 13, 'I', 'H', 'D', 'R'};

    @Autowired
    TestApi api;

    TestApi.OnboardedSchool school;
    String studentId;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Tanga");
        StudentFixtures fx = new StudentFixtures(api, school.adminToken());
        studentId = fx.admit(fx.generateClasses(fx.currentYearId()).get("Form 1A"), "Neema", "Mushi").path("id").asString();
    }

    @Test
    void photoUploadDownloadAndReplace() throws Exception {
        String token = school.adminToken();
        JsonNode profile = api.upload("PUT", "/api/v1/students/" + studentId + "/photo", "me.png", "image/png", PNG, null, token)
                .expect(200).data();
        assertThat(profile.path("hasPhoto").asBoolean()).isTrue();
        MockHttpServletResponse photo = api.raw(MockMvcRequestBuilders.get("/api/v1/students/" + studentId + "/photo"), token)
                .getResponse();
        assertThat(photo.getStatus()).isEqualTo(200);
        assertThat(photo.getContentType()).isEqualTo("image/png");
        assertThat(photo.getContentAsByteArray()).isEqualTo(PNG);

        JsonNode wrongType = api.upload("PUT", "/api/v1/students/" + studentId + "/photo", "cv.pdf", "application/pdf",
                "%PDF-1.4".getBytes(StandardCharsets.US_ASCII), null, token).expect(422).body();
        assertThat(wrongType.path("code").asString()).isEqualTo("FILE_TYPE");

        api.delete("/api/v1/students/" + studentId + "/photo", token).expect(204);
        api.get("/api/v1/students/" + studentId + "/photo", token).expect(404);
    }

    @Test
    void documentsCanBeUploadedListedDownloadedAndDeleted() throws Exception {
        String token = school.adminToken();
        byte[] pdf = "%PDF-1.4 birth certificate".getBytes(StandardCharsets.US_ASCII);
        JsonNode document = api.upload("POST", "/api/v1/students/" + studentId + "/documents", "Cheti cha Kuzaliwa.pdf",
                "application/pdf", pdf, Map.of("documentType", "BIRTH_CERTIFICATE"), token).expect(201).data();
        assertThat(document.path("fileName").asString()).isEqualTo("cheti-cha-kuzaliwa.pdf");
        String documentId = document.path("id").asString();
        assertThat(api.get("/api/v1/students/" + studentId + "/documents", token).data()).hasSize(1);

        MockHttpServletResponse download = api.raw(MockMvcRequestBuilders
                .get("/api/v1/students/" + studentId + "/documents/" + documentId), token).getResponse();
        assertThat(download.getContentAsByteArray()).isEqualTo(pdf);
        assertThat(download.getHeader("Content-Disposition")).contains("attachment");

        api.upload("POST", "/api/v1/students/" + studentId + "/documents", "run.exe", "application/octet-stream",
                new byte[]{1, 2, 3}, Map.of("documentType", "OTHER"), token).expect(422);
        // a program renamed to .pdf is refused by its content, not just its name
        assertThat(api.upload("POST", "/api/v1/students/" + studentId + "/documents", "report.pdf", "application/pdf",
                new byte[]{'M', 'Z', (byte) 0x90, 0, 3, 0}, Map.of("documentType", "OTHER"), token).expect(422).body()
                .path("code").asString()).isEqualTo("FILE_CONTENT");
        api.delete("/api/v1/students/" + studentId + "/documents/" + documentId, token).expect(204);
        assertThat(api.get("/api/v1/students/" + studentId + "/documents", token).data()).isEmpty();
    }

    @Test
    void medicalAndDisciplinaryRecords() {
        String token = school.adminToken();
        JsonNode allergy = api.post("/api/v1/students/" + studentId + "/medical-records",
                Map.of("recordType", "ALLERGY", "description", "Peanuts"), token).expect(201).data();
        api.put("/api/v1/students/" + studentId + "/medical-records/" + allergy.path("id").asString(),
                Map.of("recordType", "ALLERGY", "description", "Peanuts and penicillin"), token).expect(200);
        assertThat(api.get("/api/v1/students/" + studentId + "/medical-records", token).data().get(0)
                .path("description").asString()).isEqualTo("Peanuts and penicillin");

        String teacher = "teacher." + school.code().toLowerCase();
        api.createUser(token, teacher, "Mwalimu2026", null, "Teacher");
        String teacherToken = api.token(teacher, "Mwalimu2026");
        api.get("/api/v1/students/" + studentId + "/medical-records", teacherToken).expect(403);

        // teachers may record discipline cases
        JsonNode incident = api.post("/api/v1/students/" + studentId + "/disciplinary-records",
                Map.of("incidentDate", "2026-02-10", "description", "Late for class three times", "actionTaken", "Warning"),
                teacherToken).expect(201).data();
        assertThat(incident.path("actionTaken").asString()).isEqualTo("Warning");
        api.post("/api/v1/students/" + studentId + "/disciplinary-records",
                Map.of("incidentDate", "2099-01-01", "description", "Future"), token).expect(422);
        api.delete("/api/v1/students/" + studentId + "/disciplinary-records/" + incident.path("id").asString(), token)
                .expect(204);
        assertThat(api.get("/api/v1/students/" + studentId + "/disciplinary-records", token).data()).isEmpty();
    }
}
