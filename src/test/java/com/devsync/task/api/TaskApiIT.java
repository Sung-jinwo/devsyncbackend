package com.devsync.task.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
class TaskApiIT {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void cleanDatabase() {
        jdbc.update("delete from task_activities");
        jdbc.update("delete from task_blockers");
        jdbc.update("delete from task_dependencies");
        jdbc.update("delete from tasks");
        jdbc.update("delete from project_members");
        jdbc.update("delete from projects");
        jdbc.update("delete from users");
    }

    @Test
    void memberCreatesSoftwareTaskWithDependencyAndDevelopmentMetadata() throws Exception {
        Account lead = account("lead@example.com", "LEAD");
        Account developer = account("dev@example.com", "DEVELOPER");
        UUID projectId = project(lead);
        addMember(lead, projectId, developer.id());
        UUID dependencyId = createTask(lead, projectId, "Diseñar contrato de autenticación", null, List.of());

        MvcResult created = mockMvc.perform(post("/api/v1/projects/{projectId}/tasks", projectId)
                        .header("Authorization", bearer(developer.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskPayload(
                                "Implementar JWT",
                                "Crear registro y login con token",
                                "FEATURE",
                                "Registro 201 y login devuelve Bearer token",
                                "HIGH",
                                developer.id(),
                                "https://github.com/example/devsync",
                                "https://github.com/example/devsync/pull/12",
                                List.of(dependencyId)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taskType").value("FEATURE"))
                .andExpect(jsonPath("$.acceptanceCriteria").isNotEmpty())
                .andExpect(jsonPath("$.dependencyIds[0]").value(dependencyId.toString()))
                .andReturn();

        UUID taskId = uuid(created, "id");
        mockMvc.perform(get("/api/v1/projects/{projectId}/tasks", projectId)
                        .header("Authorization", bearer(developer.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + taskId + "')]").exists());
    }

    @Test
    void outsiderCannotReadOrCreateTasksInProject() throws Exception {
        Account lead = account("lead@example.com", "LEAD");
        Account outsider = account("out@example.com", "DEVELOPER");
        UUID projectId = project(lead);

        mockMvc.perform(get("/api/v1/projects/{projectId}/tasks", projectId)
                        .header("Authorization", bearer(outsider.token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("project_access_denied"));

        mockMvc.perform(post("/api/v1/projects/{projectId}/tasks", projectId)
                        .header("Authorization", bearer(outsider.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("Forbidden", null))))
                .andExpect(status().isForbidden());
    }

    @Test
    void assigneeMovesTaskToReviewButOnlyLeadCompletesItAndHistoryIsRecorded() throws Exception {
        Account lead = account("lead@example.com", "LEAD");
        Account developer = account("dev@example.com", "DEVELOPER");
        UUID projectId = project(lead);
        addMember(lead, projectId, developer.id());
        UUID taskId = createTask(lead, projectId, "Implementar API", developer.id(), List.of());

        changeStatus(developer, projectId, taskId, "IN_PROGRESS", 200);
        changeStatus(developer, projectId, taskId, "IN_REVIEW", 200);
        changeStatus(developer, projectId, taskId, "COMPLETED", 403);
        changeStatus(lead, projectId, taskId, "COMPLETED", 200);

        mockMvc.perform(get("/api/v1/projects/{projectId}/tasks/{taskId}/activities", projectId, taskId)
                        .header("Authorization", bearer(lead.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[3].activityType").value("STATUS_CHANGED"));
    }

    @Test
    void blockingRequiresReasonAndResolutionReturnsTaskToProgress() throws Exception {
        Account lead = account("lead@example.com", "LEAD");
        Account developer = account("dev@example.com", "DEVELOPER");
        UUID projectId = project(lead);
        addMember(lead, projectId, developer.id());
        UUID taskId = createTask(lead, projectId, "Integrar proveedor", developer.id(), List.of());
        changeStatus(developer, projectId, taskId, "IN_PROGRESS", 200);

        mockMvc.perform(post("/api/v1/projects/{projectId}/tasks/{taskId}/block", projectId, taskId)
                        .header("Authorization", bearer(developer.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/projects/{projectId}/tasks/{taskId}/block", projectId, taskId)
                        .header("Authorization", bearer(developer.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Faltan credenciales del entorno\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));

        mockMvc.perform(post("/api/v1/projects/{projectId}/tasks/{taskId}/resolve-block", projectId, taskId)
                        .header("Authorization", bearer(lead.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"solution\":\"Se entregaron credenciales temporales\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        String resolution = jdbc.queryForObject(
                "select resolution from task_blockers where task_id = ?",
                String.class,
                taskId);
        org.assertj.core.api.Assertions.assertThat(resolution).isEqualTo("Se entregaron credenciales temporales");
    }

    @Test
    void assigneeAndDependenciesMustBelongToSameProject() throws Exception {
        Account lead = account("lead@example.com", "LEAD");
        Account developer = account("dev@example.com", "DEVELOPER");
        UUID first = project(lead);
        UUID second = project(lead);
        addMember(lead, first, developer.id());
        UUID foreignTask = createTask(lead, second, "Tarea externa", null, List.of());

        mockMvc.perform(post("/api/v1/projects/{projectId}/tasks", first)
                        .header("Authorization", bearer(lead.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskPayload(
                                "Tarea inválida", "No debe crearse", "BUG", "No filtrar datos",
                                "HIGH", developer.id(), null, null, List.of(foreignTask)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_task_dependency"));
    }

    private void changeStatus(Account actor, UUID projectId, UUID taskId, String statusValue, int expected) throws Exception {
        mockMvc.perform(patch("/api/v1/projects/{projectId}/tasks/{taskId}/status", projectId, taskId)
                        .header("Authorization", bearer(actor.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + statusValue + "\"}"))
                .andExpect(status().is(expected));
    }

    private TaskPayload payload(String title, UUID assigneeId) {
        return new TaskPayload(title, "Descripción", "FEATURE", "Criterio verificable", "MEDIUM", assigneeId, null, null, List.of());
    }

    private UUID createTask(Account actor, UUID projectId, String title, UUID assigneeId, List<UUID> dependencies) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/projects/{projectId}/tasks", projectId)
                        .header("Authorization", bearer(actor.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskPayload(
                                title, "Descripción", "FEATURE", "Criterio verificable", "MEDIUM",
                                assigneeId, null, null, dependencies))))
                .andExpect(status().isCreated())
                .andReturn();
        return uuid(result, "id");
    }

    private Account account(String email, String role) throws Exception {
        MvcResult registered = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"StrongPass123!\",\"displayName\":\"User\"}"))
                .andExpect(status().isCreated()).andReturn();
        UUID id = uuid(registered, "id");
        jdbc.update("update users set role = ? where id = ?", role, id);
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"StrongPass123!\"}"))
                .andExpect(status().isOk()).andReturn();
        return new Account(id, objectMapper.readTree(login.getResponse().getContentAsString()).path("accessToken").asText());
    }

    private UUID project(Account lead) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/projects")
                        .header("Authorization", bearer(lead.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Project " + UUID.randomUUID() + "\",\"description\":\"MVP\"}"))
                .andExpect(status().isCreated()).andReturn();
        return uuid(result, "id");
    }

    private void addMember(Account lead, UUID projectId, UUID userId) throws Exception {
        mockMvc.perform(post("/api/v1/projects/{projectId}/members", projectId)
                        .header("Authorization", bearer(lead.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"" + userId + "\",\"membershipRole\":\"MEMBER\"}"))
                .andExpect(status().isCreated());
    }

    private UUID uuid(MvcResult result, String field) throws Exception {
        return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).path(field).asText());
    }

    private String bearer(String token) { return "Bearer " + token; }

    private record Account(UUID id, String token) {}

    private record TaskPayload(
            String title,
            String description,
            String taskType,
            String acceptanceCriteria,
            String priority,
            UUID assigneeId,
            String repositoryUrl,
            String pullRequestUrl,
            List<UUID> dependencyIds) {}
}
