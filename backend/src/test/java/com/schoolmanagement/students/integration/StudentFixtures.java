package com.schoolmanagement.students.integration;

import com.schoolmanagement.support.TestApi;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Builders for students API tests. */
final class StudentFixtures {

    private final TestApi api;
    private final String token;

    StudentFixtures(TestApi api, String token) {
        this.api = api;
        this.token = token;
    }

    String currentYearId() {
        for (JsonNode year : api.get("/api/v1/core/academic-years", token).expect(200).data()) {
            if (year.path("current").asBoolean()) {
                return year.path("id").asString();
            }
        }
        throw new IllegalStateException("No current year");
    }

    String createYear(String name, LocalDate start, LocalDate end) {
        return api.post("/api/v1/core/academic-years",
                Map.of("name", name, "startDate", start.toString(), "endDate", end.toString()), token)
                .expect(201).data().path("id").asString();
    }

    /** A year containing today (for attendance tests). */
    String yearAroundToday(String name) {
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Africa/Dar_es_Salaam"));
        return createYear(name, today.minusDays(120), today.plusDays(120));
    }

    /** Generates every grade × stream class of the year; returns class name → id. */
    Map<String, String> generateClasses(String yearId) {
        api.post("/api/v1/core/classes/generate", Map.of("academicYearId", yearId), token).expect(201);
        Map<String, String> byName = new HashMap<>();
        for (JsonNode c : api.get("/api/v1/core/classes?academicYearId=" + yearId, token).expect(200).data()) {
            byName.put(c.path("name").asString(), c.path("id").asString());
        }
        return byName;
    }

    static Map<String, Object> guardian(String first, String last, String phone, String relationship, boolean primary) {
        Map<String, Object> link = new LinkedHashMap<>();
        link.put("guardian", Map.of("firstName", first, "lastName", last, "phone", phone));
        link.put("relationship", relationship);
        link.put("primaryContact", primary);
        link.put("feeResponsible", primary);
        return link;
    }

    static Map<String, Object> admission(String classId, String first, String last, List<Map<String, Object>> guardians) {
        Map<String, Object> student = new LinkedHashMap<>();
        student.put("firstName", first);
        student.put("lastName", last);
        student.put("gender", "FEMALE");
        student.put("dateOfBirth", "2013-05-20");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("student", student);
        body.put("classId", classId);
        body.put("boarder", false);
        body.put("address", Map.of("region", "Arusha", "district", "Arusha Urban", "ward", "Kaloleni"));
        body.put("guardians", guardians);
        return body;
    }

    JsonNode admit(String classId, String first, String last) {
        return admit(classId, first, last, TestApi.randomPhone()[0]);
    }

    JsonNode admit(String classId, String first, String last, String guardianPhone) {
        return api.post("/api/v1/students", admission(classId, first, last,
                List.of(guardian("Mama", last, guardianPhone, "MOTHER", true))), token).expect(201).data();
    }
}
