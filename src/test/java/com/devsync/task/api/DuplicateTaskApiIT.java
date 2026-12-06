package com.devsync.task.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DuplicateTaskApiIT {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void cleanDatabase() {
        jdbc.update("delete from duplicate_reviews");
        jdbc.update("delete from task_activities");
        jdbc.update("delete from task_dependencies");
        jdbc.update("delete from tasks");
        jdbc.update("delete from project_members");
        jdbc.update("delete from projects");
        jdbc.update("delete from users");
    }

    @Test
    void similarTaskReturnsWarningWithoutCreatingUntilExplicitConfirmation() throws Exception {
        Account lead = account("lead@example.com");
        UUID projectId = project(lead);
        create(lead, projectId, payload("Implementar autenticación JWT para la API"), 201);

        MvcResult warning = create(lead, projectId, payload("Implementar autenticación JWT en API"), 202);
        String token = text(warning, "confirmationToken");

        assertThat(jdbc.queryForObject("select count(*) from tasks where project_id = ?", Integer.class, projectId)).isEqualTo(1);
        assertThat(token).isNotBlank();
        assertThat(objectMapper.readTree(warning.getResponse().getContentAsString()).path("similarTasks")).hasSize(1);

        mockMvc.perform(post("/api/v1/projects/{projectId}/tasks/duplicate-reviews/{token}/confirm", projectId, token)
                        .header("Authorization", bearer(lead.token())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Implementar autenticación JWT en API"));

        assertThat(jdbc.queryForObject("select count(*) from tasks where project_id = ?", Integer.class, projectId)).isEqualTo(2);
        assertThat(jdbc.queryForObject("select confirmed_at is not null from duplicate_reviews where confirmation_token = ?", Boolean.class, token)).isTrue();

        mockMvc.perform(post("/api/v1/projects/{projectId}/tasks/duplicate-reviews/{token}/confirm", projectId, token)
                        .header("Authorization", bearer(lead.token())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("duplicate_review_already_used"));
    }

    @Test
    void invalidAndExpiredConfirmationsAreRejected() throws Exception {
        Account lead = account("lead@example.com");
        UUID projectId = project(lead);

        mockMvc.perform(post("/api/v1/projects/{projectId}/tasks/duplicate-reviews/{token}/confirm", projectId, "missing")
                        .header("Authorization", bearer(lead.token())))
                .andExpect(status().isNotFound());

        create(lead, projectId, payload("Corregir error de autenticación JWT"), 201);
        MvcResult warning = create(lead, projectId, payload("Corregir error autenticación JWT"), 202);
        String token = text(warning, "confirmationToken");
        jdbc.update("update duplicate_reviews set expires_at = current_timestamp - interval '1' hour where confirmation_token = ?", token);

        mockMvc.perform(post("/api/v1/projects/{projectId}/tasks/duplicate-reviews/{token}/confirm", projectId, token)
                        .header("Authorization", bearer(lead.token())))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("duplicate_review_expired"));
    }

    @Test
    void similarityIsStrictlyScopedToProjectAndNoMatchCreatesDirectly() throws Exception {
        Account lead = account("lead@example.com");
        UUID first = project(lead);
        UUID second = project(lead);
        create(lead, first, payload("Configurar pipeline CI de despliegue"), 201);

        create(lead, second, payload("Configurar pipeline CI de despliegue"), 201)
                .getResponse();

        assertThat(jdbc.queryForObject("select count(*) from tasks where project_id = ?", Integer.class, second)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from duplicate_reviews where project_id = ?", Integer.class, second)).isZero();
    }

    private MvcResult create(Account actor, UUID projectId, TaskPayload payload, int expectedStatus) throws Exception {
        return mockMvc.perform(post("/api/v1/projects/{projectId}/tasks", projectId)
                        .header("Authorization", bearer(actor.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().is(expectedStatus))
                .andReturn();
    }

    private TaskPayload payload(String title) {
        return new TaskPayload(title, "Descripción verificable", "FEATURE", "Criterio verificable", "MEDIUM", List.of());
    }

    private Account account(String email) throws Exception {
        MvcResult registered = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"StrongPass123!\",\"displayName\":\"Lead\"}"))
                .andExpect(status().isCreated()).andReturn();
        UUID id = uuid(registered, "id");
        jdbc.update("update users set role = 'LEAD' where id = ?", id);
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"StrongPass123!\"}"))
                .andExpect(status().isOk()).andReturn();
        return new Account(id, text(login, "accessToken"));
    }

    private UUID project(Account lead) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/projects")
                        .header("Authorization", bearer(lead.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Project " + UUID.randomUUID() + "\",\"description\":\"MVP\"}"))
                .andExpect(status().isCreated()).andReturn();
        return uuid(result, "id");
    }

    private UUID uuid(MvcResult result, String field) throws Exception { return UUID.fromString(text(result, field)); }
    private String text(MvcResult result, String field) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).path(field).asText();
    }
    private String bearer(String token) { return "Bearer " + token; }

    private record Account(UUID id, String token) {}
    private record TaskPayload(String title, String description, String taskType,
            String acceptanceCriteria, String priority, List<UUID> dependencyIds) {}
}
