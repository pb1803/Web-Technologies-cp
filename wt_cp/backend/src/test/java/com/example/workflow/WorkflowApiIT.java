package com.example.workflow;

import com.example.workflow.security.JwtService;
import com.example.workflow.entity.AdminAccount;
import com.example.workflow.repository.AdminAccountRepository;
import com.example.workflow.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("integration")
class WorkflowApiIT {
    private static final String PASSWORD = "correct-horse-battery";
    private static final String JWT_SECRET = "integration-test-secret-that-is-at-least-32-bytes";

    @DynamicPropertySource
    static void isolatedDatasource(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> "jdbc:mysql://127.0.0.1:3307/workpilot_it?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        properties.add("spring.datasource.username", () -> "workpilot_it");
        properties.add("spring.datasource.password", () -> "workpilot_it_only");
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        properties.add("app.jwt.secret", () -> JWT_SECRET);
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AdminAccountRepository admins;
    @Autowired UserRepository users;
    @Autowired TestRestTemplate http;
    @LocalServerPort int port;

    @BeforeEach
    void clearDedicatedDatabase() {
        jdbc.update("DELETE FROM manager_users");
        jdbc.update("DELETE FROM admin_users");
        jdbc.update("DELETE FROM task_activity");
        jdbc.update("DELETE FROM task_comments");
        jdbc.update("DELETE FROM tasks");
        jdbc.update("DELETE FROM users");
    }

    @Test
    void embeddedHttpServerUsesTheIsolatedDatabase() {
        ResponseEntity<String> unauthorized = http.getForEntity("http://127.0.0.1:" + port + "/api/dashboard/stats", String.class);
        assertThat(unauthorized.getStatusCode().value()).isEqualTo(401);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> registered = http.postForEntity("http://127.0.0.1:" + port + "/api/auth/register",
                new HttpEntity<>("{\"name\":\"Socket User\",\"email\":\"socket@example.test\",\"password\":\"" + PASSWORD + "\"}", headers), String.class);
        assertThat(registered.getStatusCode().value()).isEqualTo(201);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email='socket@example.test'", Integer.class)).isEqualTo(1);
    }

    @Test
    void registrationLoginAndJwtFailuresHaveExpectedHttpStatuses() throws Exception {
        String register = "{\"name\":\"Alice\",\"email\":\"alice@example.test\",\"password\":\"" + PASSWORD + "\",\"role\":\"ADMIN\"}";
        MvcResult created = mvc.perform(post("/api/auth/register").contentType("application/json").content(register))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.user.role").value("EMPLOYEE")).andReturn();
        JsonNode auth = json.readTree(created.getResponse().getContentAsString());
        String token = auth.path("token").asText();
        assertThat(token).isNotBlank();
        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE email=?", String.class, "alice@example.test");
        assertThat(passwordEncoder.matches(PASSWORD, hash)).isTrue();

        mvc.perform(post("/api/auth/register").contentType("application/json").content(register))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/register").contentType("application/json")
                .content("{\"name\":\" \",\"email\":\"bad\",\"password\":\"short\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"alice@example.test\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user.role").value("EMPLOYEE"));
        mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"alice@example.test\",\"password\":\"incorrect-password\"}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/dashboard/stats")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard/stats").header("Authorization", "Bearer malformed.token.value"))
                .andExpect(status().isUnauthorized());
        int sig = token.lastIndexOf('.') + 1;
        String tampered = token.substring(0, sig) + (token.charAt(sig) == 'a' ? 'b' : 'a') + token.substring(sig + 1);
        mvc.perform(get("/api/dashboard/stats").header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
        String expired = new JwtService(JWT_SECRET, -1000).issue(
                new com.example.workflow.entity.AppUser("Alice", "alice@example.test", hash, com.example.workflow.entity.Role.EMPLOYEE));
        mvc.perform(get("/api/dashboard/stats").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard/stats").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void roleScopesTaskCrudAndSoftDeleteRetainAuditHistory() throws Exception {
        Auth admin = createAdmin("admin");
        Auth manager = register("Manager", "manager");
        Auth employee = register("Employee", "employee");
        Auth outsider = register("Outsider", "outsider");
        mvc.perform(patch("/api/users/{id}/role", manager.id).header("Authorization", admin.header())
                        .contentType("application/json").content("{\"role\":\"MANAGER\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("MANAGER"));
        manager = login("manager");

        mvc.perform(get("/api/users").header("Authorization", employee.header())).andExpect(status().isForbidden());
        mvc.perform(get("/api/users").header("Authorization", admin.header())).andExpect(status().isOk()).andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(4)));
        mvc.perform(get("/api/users").header("Authorization", manager.header())).andExpect(status().isOk()).andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(3)));
        mvc.perform(patch("/api/users/{id}/role", outsider.id).header("Authorization", manager.header())
                        .contentType("application/json").content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/users/{id}/role", admin.id).header("Authorization", admin.header())
                        .contentType("application/json").content("{\"role\":\"MANAGER\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/tasks").header("Authorization", employee.header()).contentType("application/json")
                        .content(taskJson("Forbidden task", employee.id)))
                .andExpect(status().isForbidden());

        MvcResult created = mvc.perform(post("/api/tasks").header("Authorization", manager.header())
                        .contentType("application/json").content(taskJson("Quarterly report", employee.id)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("TODO")).andReturn();
        long taskId = json.readTree(created.getResponse().getContentAsString()).path("id").asLong();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tasks WHERE id=? AND deleted=0", Integer.class, taskId)).isEqualTo(1);
        mvc.perform(get("/api/tasks").header("Authorization", admin.header())).andExpect(status().isOk()).andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)));
        mvc.perform(get("/api/tasks/{id}", taskId).header("Authorization", outsider.header())).andExpect(status().isForbidden());
        mvc.perform(get("/api/tasks/{id}", taskId).header("Authorization", employee.header())).andExpect(status().isOk());
        mvc.perform(put("/api/tasks/{id}", taskId).header("Authorization", employee.header()).contentType("application/json")
                        .content(taskJson("Manipulated", employee.id)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/tasks").header("Authorization", outsider.header())).andExpect(status().isOk()).andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(0)));

        mvc.perform(post("/api/tasks/{id}/comments", taskId).header("Authorization", employee.header()).contentType("application/json")
                        .content("{\"body\":\"Starting the report\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.body").value("Starting the report"));
        mvc.perform(patch("/api/tasks/{id}/status", taskId).header("Authorization", employee.header()).contentType("application/json")
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/tasks/{id}/status", taskId).header("Authorization", employee.header()).contentType("application/json")
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/tasks/{id}/status", taskId).header("Authorization", employee.header()).contentType("application/json")
                        .content("{\"status\":\"IN_REVIEW\"}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/tasks/{id}/status", taskId).header("Authorization", manager.header()).contentType("application/json")
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/tasks/{id}/comments", taskId).header("Authorization", employee.header()))
                .andExpect(status().isOk()).andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)));
        mvc.perform(get("/api/tasks/{id}/activity", taskId).header("Authorization", manager.header()))
                .andExpect(status().isOk()).andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(6)));
        mvc.perform(get("/api/tasks/{id}/activity", taskId).header("Authorization", outsider.header())).andExpect(status().isForbidden());
        mvc.perform(put("/api/tasks/{id}", taskId).header("Authorization", manager.header()).contentType("application/json")
                        .content(taskJson("Updated report", outsider.id)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Updated report")).andExpect(jsonPath("$.assignee.id").value(outsider.id));
        mvc.perform(delete("/api/tasks/{id}", taskId).header("Authorization", manager.header())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/tasks/{id}", taskId).header("Authorization", admin.header())).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT deleted FROM tasks WHERE id=?", Boolean.class, taskId)).isTrue();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_comments WHERE task_id=?", Integer.class, taskId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_activity WHERE task_id=? AND action='DELETED'", Integer.class, taskId)).isEqualTo(1);
        mvc.perform(patch("/api/users/{id}/active", outsider.id).header("Authorization", admin.header())
                        .contentType("application/json").content("{\"active\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/api/dashboard/stats").header("Authorization", outsider.header())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/tasks/{id}", taskId).header("Authorization", admin.header())).andExpect(status().isNotFound());
        mvc.perform(get("/api/tasks").header("Authorization", admin.header())).andExpect(status().isOk()).andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(0)));
    }

    @Test
    void rejectionRequiresCommentPersistsCommentAndCanBeApprovedAfterResubmission() throws Exception {
        Auth admin = createAdmin("review-admin");
        Auth manager = register("Reviewer", "reviewer");
        Auth employee = register("Author", "author");
        mvc.perform(patch("/api/users/{id}/role", manager.id).header("Authorization", admin.header())
                        .contentType("application/json").content("{\"role\":\"MANAGER\"}"))
                .andExpect(status().isOk());
        manager = login("reviewer");
        MvcResult created = mvc.perform(post("/api/tasks").header("Authorization", manager.header()).contentType("application/json")
                        .content(taskJson("Review flow", employee.id)))
                .andExpect(status().isOk()).andReturn();
        long id = json.readTree(created.getResponse().getContentAsString()).path("id").asLong();
        for (String next : new String[]{"IN_PROGRESS", "IN_REVIEW"}) {
            mvc.perform(patch("/api/tasks/{id}/status", id).header("Authorization", employee.header())
                            .contentType("application/json").content("{\"status\":\"" + next + "\"}"))
                    .andExpect(status().isOk());
        }
        mvc.perform(patch("/api/tasks/{id}/status", id).header("Authorization", manager.header()).contentType("application/json")
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT status FROM tasks WHERE id=?", String.class, id)).isEqualTo("IN_REVIEW");
        mvc.perform(patch("/api/tasks/{id}/status", id).header("Authorization", manager.header()).contentType("application/json")
                        .content("{\"status\":\"IN_PROGRESS\",\"comment\":\"Please add sources\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_comments WHERE task_id=? AND body='Please add sources'", Integer.class, id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_activity WHERE task_id=? AND action='REJECTED'", Integer.class, id)).isEqualTo(1);
        for (String next : new String[]{"IN_REVIEW", "DONE"}) {
            String actor = next.equals("DONE") ? manager.header() : employee.header();
            mvc.perform(patch("/api/tasks/{id}/status", id).header("Authorization", actor).contentType("application/json")
                            .content("{\"status\":\"" + next + "\"}"))
                    .andExpect(status().isOk());
        }
        assertThat(jdbc.queryForObject("SELECT status FROM tasks WHERE id=?", String.class, id)).isEqualTo("DONE");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_activity WHERE task_id=? AND action='APPROVED'", Integer.class, id)).isEqualTo(1);
    }

    private Auth createAdmin(String prefix) throws Exception {
        Auth user = register(prefix, prefix);
        jdbc.update("UPDATE users SET role='ADMIN' WHERE id=?", user.id);
        var profile = users.findById(user.id).orElseThrow();
        admins.save(new AdminAccount(profile, profile.getEmail(), profile.getPasswordHash(), true));
        return login(prefix);
    }

    private Auth register(String name, String local) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/register").contentType("application/json")
                        .content("{\"name\":\"" + name + "\",\"email\":\"" + local + "@example.test\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        return new Auth(body.path("user").path("id").asLong(), body.path("token").asText());
    }

    private Auth login(String local) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType("application/json")
                        .content("{\"email\":\"" + local + "@example.test\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        return new Auth(body.path("user").path("id").asLong(), body.path("token").asText());
    }

    private String taskJson(String title, long assigneeId) {
        return "{\"title\":\"" + title + "\",\"description\":\"Integration test\",\"assigneeId\":" + assigneeId + ",\"priority\":\"HIGH\"}";
    }

    private record Auth(long id, String token) { String header() { return "Bearer " + token; } }
}
