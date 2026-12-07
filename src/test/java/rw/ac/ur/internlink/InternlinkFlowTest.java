package rw.ac.ur.internlink;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class InternlinkFlowTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) throws Exception {
        registry.add("app.uploads.dir", () -> {
            try {
                return Files.createTempDirectory("internlink-uploads").toString();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        registry.add("app.seed.demo", () -> "true");
        registry.add("app.jwt.secret", () -> "test-secret-test-secret-test-secret-123456");
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper om;

    private JsonNode call(MockHttpServletRequestBuilder req, String token, Object body, int expected) throws Exception {
        if (token != null) {
            req.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(body));
        }
        MvcResult result = mvc.perform(req).andExpect(status().is(expected)).andReturn();
        String text = result.getResponse().getContentAsString();
        return text.isBlank() ? om.nullNode() : om.readTree(text);
    }

    private String login(String email, String password) throws Exception {
        return call(post("/api/auth/login"), null, Map.of("email", email, "password", password), 200)
                .get("token").asText();
    }

    @Test
    void healthAndPublicEndpoints() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        JsonNode meta = call(get("/api/meta"), null, null, 200);
        assertThat(meta.get("districts")).hasSize(30);
        JsonNode page = call(get("/api/internships?size=50"), null, null, 200);
        assertThat(page.get("totalElements").asLong()).isGreaterThanOrEqualTo(10);
        call(get("/api/internships?skills=Python,SQL&paid=true"), null, null, 200);
        call(get("/api/stats/public"), null, null, 200);
        call(get("/api/announcements/public"), null, null, 200);
        call(get("/api/student/dashboard"), null, null, 401);
    }

    @Test
    void studentAndCompanyFlow() throws Exception {
        // A new student cannot send applications before finishing the profile.
        JsonNode reg = call(post("/api/auth/register/student"), null, Map.of("fullName", "Test Student",
                "email", "new.student@example.com", "password", "Password1", "studentNumber", "229999999"), 201);
        String newToken = reg.get("token").asText();
        call(post("/api/auth/register/student"), null, Map.of("fullName", "Short", "email", "short@example.com",
                "password", "Password1", "studentNumber", "12345678"), 400);
        JsonNode firstInternship = call(get("/api/internships"), null, null, 200).get("content").get(0);
        call(post("/api/student/list/" + firstInternship.get("id").asLong()), newToken, null, 200);
        call(post("/api/student/list/send"), newToken, Map.of(), 400);

        // The new student completes the profile and uploads a CV.
        call(patch("/api/student/profile"), newToken, Map.of("phone", "0788111222", "department", "Computer Science",
                "yearOfStudy", 3, "district", "Gasabo"), 200);
        call(put("/api/student/profile/skills"), newToken, Map.of("skills", java.util.List.of("Python", "SQL")), 200);
        MockMultipartFile cv = new MockMultipartFile("file", "cv.pdf", "application/pdf", "%PDF-1.4 test".getBytes());
        mvc.perform(multipart("/api/student/profile/cv").file(cv).header("Authorization", "Bearer " + newToken))
                .andExpect(status().isOk());
        JsonNode sent = call(post("/api/student/list/send"), newToken, Map.of("coverNote", "Hello"), 200);
        assertThat(sent.get("sent").asInt()).isEqualTo(1);

        // Demo student sends their list.
        String student = login("student@ur.ac.rw", "Student@123");
        JsonNode dashboard = call(get("/api/student/dashboard"), student, null, 200);
        assertThat(dashboard.get("inList").asLong()).isEqualTo(2);
        JsonNode result = call(post("/api/student/list/send"), student, Map.of(), 200);
        assertThat(result.get("sent").asInt()).isEqualTo(2);
        long applicationId = result.get("applications").get(0).get("id").asLong();

        // The company opens it, schedules an interview, then accepts.
        String company = login("company@inzira.rw", "Company@123");
        JsonNode detail = call(get("/api/company/applications/" + applicationId), company, null, 200);
        assertThat(detail.get("status").asText()).isEqualTo("UNDER_REVIEW");
        String at = Instant.now().plus(3, ChronoUnit.DAYS).toString();
        detail = call(post("/api/company/applications/" + applicationId + "/interview"), company,
                Map.of("at", at, "location", "Head office"), 200);
        assertThat(detail.get("status").asText()).isEqualTo("INTERVIEW");
        detail = call(post("/api/company/applications/" + applicationId + "/status"), company,
                Map.of("status", "ACCEPTED", "note", "Welcome"), 200);
        assertThat(detail.get("status").asText()).isEqualTo("ACCEPTED");
        JsonNode mine = call(get("/api/student/applications/" + applicationId), student, null, 200);
        assertThat(mine.get("status").asText()).isEqualTo("ACCEPTED");
        assertThat(mine.get("events")).hasSizeGreaterThanOrEqualTo(4);

        // Withdraw and undo on another application.
        JsonNode apps = call(get("/api/student/applications?status=SUBMITTED"), student, null, 200);
        long other = apps.get(0).get("id").asLong();
        assertThat(call(post("/api/student/applications/" + other + "/withdraw"), student, null, 200)
                .get("status").asText()).isEqualTo("WITHDRAWN");
        assertThat(call(post("/api/student/applications/" + other + "/undo-withdraw"), student, null, 200)
                .get("status").asText()).isEqualTo("SUBMITTED");

        // Messages between both sides.
        call(post("/api/messages/threads/" + applicationId), student, Map.of("body", "Thank you"), 201);
        JsonNode threads = call(get("/api/messages/threads"), company, null, 200);
        assertThat(threads.toString()).contains("Thank you");
        assertThat(call(get("/api/messages/unread-count"), company, null, 200).get("count").asLong()).isPositive();
        call(get("/api/messages/threads/" + applicationId), company, null, 200);

        // Notifications reached the student.
        assertThat(call(get("/api/notifications"), student, null, 200).size()).isPositive();

        // Roles are enforced.
        call(get("/api/manage/stats"), student, null, 403);
        call(get("/api/company/dashboard"), student, null, 403);
    }

    @Test
    void officeAndAdminFlow() throws Exception {
        String coordinator = login("coordinator@ur.ac.rw", "Coordinator@123");
        JsonNode stats = call(get("/api/manage/stats"), coordinator, null, 200);
        assertThat(stats.get("students").asLong()).isGreaterThanOrEqualTo(3);
        call(get("/api/admin/users"), coordinator, null, 403);

        // A new company waits for verification before posting.
        String company = call(post("/api/auth/register/company"), null, Map.of("fullName", "Test Contact",
                "email", "hr@newco.rw", "password", "Password1", "companyName", "NewCo"), 201).get("token").asText();
        Map<String, Object> internship = Map.of("title", "Support Intern", "description", "Help users",
                "district", "Gasabo", "workMode", "ONSITE", "durationMonths", 3, "paid", false, "slots", 1,
                "deadline", LocalDate.now().plusDays(10).toString(), "skills", java.util.List.of("Linux"));
        call(post("/api/company/internships"), company, internship, 403);
        JsonNode pending = call(get("/api/manage/companies?status=PENDING&q=newco"), coordinator, null, 200);
        long companyId = pending.get("content").get(0).get("id").asLong();
        call(post("/api/manage/companies/" + companyId + "/reject"), coordinator, Map.of("note", ""), 400);
        call(post("/api/manage/companies/" + companyId + "/verify"), coordinator, Map.of(), 200);
        JsonNode created = call(post("/api/company/internships"), company, internship, 201);
        assertThat(created.get("summary").get("acceptingApplications").asBoolean()).isTrue();

        // Announcements and exports.
        call(post("/api/manage/announcements"), coordinator, Map.of("title", "Career fair on Friday",
                "audience", "STUDENTS"), 201);
        mvc.perform(get("/api/manage/export/applications.csv").header("Authorization", "Bearer " + coordinator))
                .andExpect(status().isOk());

        // The super admin sees every account and the audit log.
        String admin = login("admin@internlink.local", "Admin@12345");
        JsonNode users = call(get("/api/admin/users?size=50"), admin, null, 200);
        assertThat(users.get("totalElements").asLong()).isGreaterThanOrEqualTo(8);
        JsonNode staff = call(post("/api/admin/users"), admin, Map.of("fullName", "New Officer",
                "email", "officer@ur.ac.rw", "password", "Password1", "role", "COORDINATOR"), 201);
        call(post("/api/admin/users/" + staff.get("id").asLong() + "/disable"), admin, null, 200);
        call(post("/api/auth/login"), null, Map.of("email", "officer@ur.ac.rw", "password", "Password1"), 403);
        assertThat(call(get("/api/admin/audit"), admin, null, 200).get("totalElements").asLong()).isPositive();
        call(get("/api/manage/stats"), admin, null, 200);
    }
}
