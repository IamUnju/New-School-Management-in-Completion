package com.schoolmanagement.support;

import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Builders for finance and examination API tests: a school with classes, students and fee structures. */
public final class FeeFixtures {

    private final TestApi api;
    private final String token;

    public FeeFixtures(TestApi api, String token) {
        this.api = api;
        this.token = token;
    }

    public JsonNode currentYear() {
        for (JsonNode year : api.get("/api/v1/core/academic-years", token).expect(200).data()) {
            if (year.path("current").asBoolean()) {
                return year;
            }
        }
        throw new IllegalStateException("No current year");
    }

    /** Term ids of the current year, by term number (index 0 = Term 1). */
    public List<String> terms() {
        List<String> ids = new ArrayList<>();
        currentYear().path("terms").forEach(t -> ids.add(t.path("id").asString()));
        return ids;
    }

    public Map<String, String> generateClasses(String yearId) {
        api.post("/api/v1/core/classes/generate", Map.of("academicYearId", yearId), token).expect(201);
        Map<String, String> byName = new HashMap<>();
        for (JsonNode c : api.get("/api/v1/core/classes?academicYearId=" + yearId, token).expect(200).data()) {
            byName.put(c.path("name").asString(), c.path("id").asString());
            byName.put("grade:" + c.path("name").asString(), c.path("gradeLevelId").asString());
        }
        return byName;
    }

    /** Waits for the default fee categories (created by an event listener) and returns code → id. */
    public Map<String, String> categories() {
        return await(() -> {
            Map<String, String> byCode = new HashMap<>();
            api.get("/api/v1/finance/categories", token).expect(200).data()
                    .forEach(c -> byCode.put(c.path("code").asString(), c.path("id").asString()));
            return byCode.size() >= 6 ? byCode : null;
        }, "default fee categories");
    }

    public static Map<String, Object> item(String categoryId, String termId, long amount) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("categoryId", categoryId);
        item.put("termId", termId);
        item.put("amount", amount);
        return item;
    }

    /** Creates and activates a fee structure; returns its id. */
    public String activeStructure(String yearId, String gradeLevelId, String name, List<Map<String, Object>> items) {
        String id = api.post("/api/v1/finance/structures", Map.of("academicYearId", yearId, "gradeLevelId", gradeLevelId,
                "name", name, "effectiveFrom", "2027-01-08", "items", items), token).expect(201).data().path("id").asString();
        api.post("/api/v1/finance/structures/" + id + "/activate", null, token).expect(200);
        return id;
    }

    /** Admits a student with a primary-contact guardian; returns the student id. */
    public String admit(String classId, String first, String last, boolean boarder, String guardianPhone) {
        Map<String, Object> student = new LinkedHashMap<>();
        student.put("firstName", first);
        student.put("lastName", last);
        student.put("gender", "FEMALE");
        student.put("dateOfBirth", "2013-05-20");
        Map<String, Object> guardian = new LinkedHashMap<>();
        guardian.put("guardian", Map.of("firstName", "Mama", "lastName", last, "phone", guardianPhone));
        guardian.put("relationship", "MOTHER");
        guardian.put("primaryContact", true);
        guardian.put("feeResponsible", true);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("student", student);
        body.put("classId", classId);
        body.put("boarder", boarder);
        body.put("guardians", List.of(guardian));
        return api.post("/api/v1/students", body, token).expect(201).data().path("id").asString();
    }

    public String methodId(String code) {
        for (JsonNode m : api.get("/api/v1/finance/payment-methods", token).expect(200).data()) {
            if (m.path("code").asString().equals(code)) {
                return m.path("id").asString();
            }
        }
        throw new IllegalStateException("No payment method " + code);
    }

    public JsonNode pay(String studentId, long amount, String methodCode, String reference) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("studentId", studentId);
        body.put("amount", amount);
        body.put("paymentMethodId", methodId(methodCode));
        if (reference != null) {
            body.put("reference", reference);
        }
        body.put("payerName", "Mama");
        return api.post("/api/v1/finance/payments", body, token).expect(201).data();
    }

    public static <T> T await(Supplier<T> check, String what) {
        long deadline = System.currentTimeMillis() + 20_000;
        while (System.currentTimeMillis() < deadline) {
            T value = check.get();
            if (value != null && !(value instanceof Boolean b && !b)) {
                return value;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("Timed out waiting for " + what);
    }
}
