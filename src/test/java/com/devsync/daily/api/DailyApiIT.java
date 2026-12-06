package com.devsync.daily.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class DailyApiIT {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void cleanDatabase() {
        jdbc.update("delete from daily_updates");
        jdbc.update("delete from duplicate_reviews");
        jdbc.update("delete from task_activities");
        jdbc.update("delete from task_dependencies");
        jdbc.update("delete from tasks");
        jdbc.update("delete from project_members");
        jdbc.update("delete from projects");
        jdbc.update("delete from users");
    }

    @Test
    void membersCreateOneDailyPerDateAndCanFilterHistory() throws Exception {
        Account lead = account("lead@example.com", "LEAD");
        Account developer = account("dev@example.com", "DEVELOPER");
        UUID projectId = project(lead);
        addMember(lead, projectId, developer.id());

        createDaily(developer, projectId, "2026-12-05", "Terminé autenticación", "Implementaré permisos", "Sin bloqueo", "");
        mockMvc.perform(post("/api/v1/projects/{projectId}/daily-updates", projectId)
                        .header("Authorization", bearer(developer.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(daily("2026-12-05", "Repetido", "Repetido", null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("daily_already_exists"));

        mockMvc.perform(get("/api/v1/projects/{projectId}/daily-updates?date=2026-12-05", projectId)
                        .header("Authorization", bearer(lead.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].completedWork").value("Terminé autenticación"));
    }

    @Test
    void dailySummaryIsDeterministicAndReturnsSourceReferences() throws Exception {
        Account lead = account("lead@example.com", "LEAD");
        Account developer = account("dev@example.com", "DEVELOPER");
        UUID projectId = project(lead);
        addMember(lead, projectId, developer.id());
        createDaily(lead, projectId, "2026-12-05", "Revisé PR", "Publicaré versión", null, null);
        createDaily(developer, projectId, "2026-12-05", "Implementé JWT", "Agregaré tests", "Falta secreto", "Ayuda de DevOps");

        mockMvc.perform(get("/api/v1/projects/{projectId}/daily-summaries?date=2026-12-05", projectId)
                        .header("Authorization", bearer(developer.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updateCount").value(2))
                .andExpect(jsonPath("$.blockerCount").value(1))
                .andExpect(jsonPath("$.summary").value(org.hamcrest.Matchers.containsString("Implementé JWT")))
                .andExpect(jsonPath("$.sources.length()").value(2))
                .andExpect(jsonPath("$.sources[0].type").value("DAILY_UPDATE"));
    }

    @Test
    void outsiderCannotReadDailiesAndEmptyDateHasExplicitSummary() throws Exception {
        Account lead = account("lead@example.com", "LEAD");
        Account outsider = account("out@example.com", "DEVELOPER");
        UUID projectId = project(lead);

        mockMvc.perform(get("/api/v1/projects/{projectId}/daily-updates", projectId)
                        .header("Authorization", bearer(outsider.token())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/projects/{projectId}/daily-summaries?date=2026-12-04", projectId)
                        .header("Authorization", bearer(lead.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updateCount").value(0))
                .andExpect(jsonPath("$.summary").value("No hay actualizaciones para la fecha solicitada."));
    }

    private void createDaily(Account actor, UUID projectId, String date, String done, String next, String blockers, String support) throws Exception {
        mockMvc.perform(post("/api/v1/projects/{projectId}/daily-updates", projectId)
                        .header("Authorization", bearer(actor.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(daily(date, done, next, blockers, support)))
                .andExpect(status().isCreated());
    }

    private String daily(String date, String done, String next, String blockers, String support) throws Exception {
        return objectMapper.writeValueAsString(new DailyPayload(date, done, next, blockers, support));
    }

    private Account account(String email, String role) throws Exception {
        MvcResult registered = mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"StrongPass123!\",\"displayName\":\"User\"}"))
                .andExpect(status().isCreated()).andReturn();
        UUID id = uuid(registered, "id");
        jdbc.update("update users set role = ? where id = ?", role, id);
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"StrongPass123!\"}"))
                .andExpect(status().isOk()).andReturn();
        return new Account(id, text(login, "accessToken"));
    }

    private UUID project(Account lead) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/projects").header("Authorization", bearer(lead.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Project " + UUID.randomUUID() + "\",\"description\":\"MVP\"}"))
                .andExpect(status().isCreated()).andReturn();
        return uuid(result, "id");
    }

    private void addMember(Account lead, UUID projectId, UUID userId) throws Exception {
        mockMvc.perform(post("/api/v1/projects/{projectId}/members", projectId).header("Authorization", bearer(lead.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"" + userId + "\",\"membershipRole\":\"MEMBER\"}"))
                .andExpect(status().isCreated());
    }

    private UUID uuid(MvcResult result, String field) throws Exception { return UUID.fromString(text(result, field)); }
    private String text(MvcResult result, String field) throws Exception { return objectMapper.readTree(result.getResponse().getContentAsString()).path(field).asText(); }
    private String bearer(String token) { return "Bearer " + token; }

    private record Account(UUID id, String token) {}
    private record DailyPayload(String updateDate, String completedWork, String plannedWork, String blockers, String supportNeeded) {}
}
