package com.schoolmanagement.support;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Thin HTTP client for API tests: real JSON over MockMvc, real JWTs from the real login endpoint.
 */
@TestComponent
public class TestApi {

    public static final String SUPER_ADMIN = "superadmin";
    public static final String SUPER_ADMIN_PASSWORD = "TestSuper2026";
    public static final String ADMIN_PASSWORD = "SchoolAdmin2026";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final MockMvc mvc;
    private final JsonMapper json;

    public TestApi(MockMvc mvc, JsonMapper json) {
        this.mvc = mvc;
        this.json = json;
    }

    public record Response(int status, JsonNode body) {
        public JsonNode data() {
            return body.path("data");
        }

        public Response expect(int expected) {
            assertThat(status).as("HTTP status, body: %s", body).isEqualTo(expected);
            return this;
        }
    }

    public Response get(String path, String token) {
        return send(MockMvcRequestBuilders.get(path), null, token, null);
    }

    public Response get(String path, String token, String schoolHeader) {
        return send(MockMvcRequestBuilders.get(path), null, token, schoolHeader);
    }

    public Response post(String path, Object body, String token) {
        return send(MockMvcRequestBuilders.post(path), body, token, null);
    }

    public Response put(String path, Object body, String token) {
        return send(MockMvcRequestBuilders.put(path), body, token, null);
    }

    public Response delete(String path, String token) {
        return send(MockMvcRequestBuilders.delete(path), null, token, null);
    }

    /** Multipart upload of one file part named "file", with optional query parameters. */
    public Response upload(String method, String path, String filename, String contentType, byte[] content,
                           Map<String, String> params, String token) {
        var request = MockMvcRequestBuilders.multipart(org.springframework.http.HttpMethod.valueOf(method), path)
                .file(new org.springframework.mock.web.MockMultipartFile("file", filename, contentType, content));
        if (params != null) {
            params.forEach(request::param);
        }
        return send(request, null, token, null);
    }

    /** Raw response (downloads). */
    public MvcResult raw(org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<?> request, String token) {
        try {
            if (token != null) {
                request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            }
            return mvc.perform(request).andReturn();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public Response send(org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<?> request, Object body, String token, String schoolHeader) {
        try {
            if (body != null) {
                request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
            }
            if (token != null) {
                request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            }
            if (schoolHeader != null) {
                request.header("X-School-Id", schoolHeader);
            }
            MvcResult result = mvc.perform(request).andReturn();
            String content = result.getResponse().getContentAsString();
            JsonNode node = content.isBlank() ? json.createObjectNode() : json.readTree(content);
            return new Response(result.getResponse().getStatus(), node);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Signs in and returns the full login payload. */
    public JsonNode login(String identifier, String password) {
        return post("/api/v1/auth/login", Map.of("identifier", identifier, "password", password), null)
                .expect(200).data();
    }

    public String token(String identifier, String password) {
        return login(identifier, password).path("accessToken").asString();
    }

    public String superAdminToken() {
        return token(SUPER_ADMIN, SUPER_ADMIN_PASSWORD);
    }

    /** Onboarded school with its administrator signed in. */
    public record OnboardedSchool(UUID schoolId, String code, String adminUsername, String adminToken) {
    }

    public OnboardedSchool onboardSchool(String namePrefix) {
        String suffix = Integer.toString(RANDOM.nextInt(1_000_000));
        String code = ("S" + suffix + "X").substring(0, Math.min(8, suffix.length() + 2));
        String adminUsername = "admin." + namePrefix.toLowerCase().replaceAll("[^a-z]", "") + suffix;
        Map<String, Object> body = onboardingRequest(code, namePrefix + " School " + suffix, adminUsername);
        JsonNode data = post("/api/v1/platform/schools", body, superAdminToken()).expect(201).data();
        UUID schoolId = UUID.fromString(data.path("school").path("id").asString());
        return new OnboardedSchool(schoolId, code, adminUsername, token(adminUsername, ADMIN_PASSWORD));
    }

    public static Map<String, Object> onboardingRequest(String code, String name, String adminUsername) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("schoolCode", code);
        body.put("school", Map.of("name", name, "schoolType", "PRIVATE", "phone", "0754000111"));
        body.put("currencyCode", "TZS");
        body.put("educationLevels", List.of("PRE_PRIMARY", "PRIMARY", "O_LEVEL", "A_LEVEL"));
        body.put("streams", List.of("A", "B"));
        body.put("academicYear", Map.of("name", "2027", "startDate", "2027-01-08", "endDate", "2027-12-05"));
        body.put("terms", List.of(
                Map.of("name", "Term 1", "termNumber", 1, "startDate", "2027-01-08", "endDate", "2027-06-06"),
                Map.of("name", "Term 2", "termNumber", 2, "startDate", "2027-07-07", "endDate", "2027-12-05")));
        body.put("administrator", Map.of("username", adminUsername, "firstName", "Asha", "lastName", "Mwakyusa",
                "password", ADMIN_PASSWORD));
        return body;
    }

    /** A random valid Tanzanian mobile number in local format, plus its E.164 form. */
    public static String[] randomPhone() {
        String nine = "7" + String.format("%08d", RANDOM.nextInt(100_000_000));
        return new String[]{"0" + nine, "+255" + nine};
    }

    public String roleId(String adminToken, String roleName) {
        for (JsonNode role : get("/api/v1/identity/roles", adminToken).expect(200).data()) {
            if (role.path("name").asString().equals(roleName)) {
                return role.path("id").asString();
            }
        }
        throw new IllegalStateException("Role not found: " + roleName);
    }

    /** Creates a user in the admin's school with the given role names; returns the user id. */
    public String createUser(String adminToken, String username, String password, String phone, String... roleNames) {
        List<String> roleIds = java.util.Arrays.stream(roleNames).map(name -> roleId(adminToken, name)).toList();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("firstName", "Test");
        body.put("lastName", "User");
        body.put("password", password);
        body.put("roleIds", roleIds);
        if (phone != null) {
            body.put("phone", phone);
        }
        return post("/api/v1/identity/users", body, adminToken).expect(201).data().path("id").asString();
    }

    /** Registers a teacher (employee with a teacher profile); returns the employee id. */
    public String createTeacher(String adminToken, String firstName, String lastName, Integer maxPeriodsPerWeek) {
        Map<String, Object> teacher = new LinkedHashMap<>();
        if (maxPeriodsPerWeek != null) {
            teacher.put("maxPeriodsPerWeek", maxPeriodsPerWeek);
        }
        teacher.put("specialization", "General");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("firstName", firstName);
        body.put("lastName", lastName);
        body.put("gender", "FEMALE");
        body.put("teacher", teacher);
        return post("/api/v1/hr/employees", body, adminToken).expect(201).data().path("id").asString();
    }

    /** Creates the teacher's login (Teacher role) and returns a token for it. */
    public String teacherLogin(String adminToken, String employeeId, String username) {
        post("/api/v1/hr/employees/" + employeeId + "/login", Map.of("username", username, "password", "Mwalimu2026"), adminToken)
                .expect(201);
        return token(username, "Mwalimu2026");
    }

    /** Waits until the academic defaults created after onboarding (an event listener) are visible. */
    public void awaitAcademicDefaults(String adminToken) {
        long deadline = System.currentTimeMillis() + 20_000;
        while (System.currentTimeMillis() < deadline) {
            JsonNode subjects = get("/api/v1/academics/subjects", adminToken).expect(200).data();
            JsonNode curriculums = get("/api/v1/academics/curriculums", adminToken).expect(200).data();
            if (subjects.size() > 0 && curriculums.size() > 0 && curriculums.get(0).path("subjects").size() > 0) {
                return;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("Academic defaults were not created");
    }
}
