package com.schoolmanagement.students.integration;

import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class ImportIntegrationTest {

    private static final String HEADER = "admission_number,first_name,last_name,gender,date_of_birth,class,is_boarder,"
            + "guardian_first_name,guardian_last_name,guardian_phone,guardian_relationship\n";

    @Autowired
    TestApi api;

    TestApi.OnboardedSchool school;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Kigoma");
        StudentFixtures fx = new StudentFixtures(api, school.adminToken());
        fx.generateClasses(fx.currentYearId());
    }

    private JsonNode upload(String csv, boolean commit) {
        return api.upload("POST", "/api/v1/students/import", "students.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8), Map.of("commit", Boolean.toString(commit)), school.adminToken())
                .expect(200).data();
    }

    private long studentCount() {
        return api.get("/api/v1/students", school.adminToken()).expect(200).body().path("totalElements").asLong();
    }

    @Test
    void invalidRowsAreReportedAndNothingIsSaved() {
        String csv = HEADER
                + "K-001,Neema,Mushi,F,2015-03-14,Form 1A,no,Joseph,Mushi,0754123456,baba\n"
                + "K-001,Baraka,,X,31/02/2014,Form 9Z,maybe,Rehema,Lyimo,12345,friend\n";
        JsonNode report = upload(csv, true);
        assertThat(report.path("committed").asBoolean()).isFalse();
        assertThat(report.path("totalRows").asInt()).isEqualTo(2);
        assertThat(report.path("validRows").asInt()).isEqualTo(1);
        assertThat(report.path("errors").findValuesAsString("column")).contains("admission_number", "last_name", "gender",
                "date_of_birth", "class", "is_boarder", "guardian_phone", "guardian_relationship");
        assertThat(report.path("errors").findValuesAsString("row")).containsOnly("3");
        assertThat(studentCount()).isZero();
    }

    @Test
    void validFileIsValidatedThenImportedWithSharedGuardians() {
        String phone = TestApi.randomPhone()[0];
        String csv = HEADER
                + ",Neema,Mushi,F,14/03/2015,form 1a,no,Joseph,Mushi," + phone + ",FATHER\n"
                + ",Amani,Mushi,M,2016-07-01,Standard 5B,yes,Joseph,Mushi," + phone + ",baba\n"
                + "OLD/77,Asha,Juma,Ke,,Form 2A,,Rehema,Juma," + TestApi.randomPhone()[0] + ",\n";
        JsonNode dryRun = upload(csv, false);
        assertThat(dryRun.path("errors")).isEmpty();
        assertThat(dryRun.path("validRows").asInt()).isEqualTo(3);
        assertThat(dryRun.path("committed").asBoolean()).isFalse();
        assertThat(studentCount()).isZero();

        JsonNode imported = upload(csv, true);
        assertThat(imported.path("committed").asBoolean()).isTrue();
        assertThat(imported.path("studentsCreated").asInt()).isEqualTo(3);
        assertThat(imported.path("guardiansCreated").asInt()).isEqualTo(2);
        assertThat(imported.path("guardiansReused").asInt()).isEqualTo(1);
        assertThat(studentCount()).isEqualTo(3);

        JsonNode asha = api.get("/api/v1/students?q=asha", school.adminToken()).body().path("content").get(0);
        assertThat(asha.path("admissionNumber").asString()).isEqualTo("OLD/77");
        assertThat(asha.path("className").asString()).isEqualTo("Form 2A");
        assertThat(asha.path("gender").asString()).isEqualTo("FEMALE");
        JsonNode amani = api.get("/api/v1/students?q=amani", school.adminToken()).body().path("content").get(0);
        assertThat(amani.path("boarder").asBoolean()).isTrue();

        // importing the same numbered row again is reported as a duplicate admission number
        JsonNode again = upload(HEADER + "OLD/77,Asha,Juma,F,,Form 2A,,Rehema,Juma," + TestApi.randomPhone()[0] + ",\n", true);
        assertThat(again.path("errors").get(0).path("message").asString()).contains("Already used");
    }

    @Test
    void templateDownloadsAndWrongFormatIsRejected() {
        var template = api.raw(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/v1/students/import/template"), school.adminToken()).getResponse();
        assertThat(template.getStatus()).isEqualTo(200);
        assertThat(new String(template.getContentAsByteArray(), StandardCharsets.UTF_8)).contains("guardian_phone");
        api.upload("POST", "/api/v1/students/import", "students.pdf", "application/pdf", new byte[]{1},
                null, school.adminToken()).expect(422);
    }
}
