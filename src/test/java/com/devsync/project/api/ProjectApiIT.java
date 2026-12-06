package com.devsync.project.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProjectApiIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("delete from project_members");
        jdbcTemplate.update("delete from projects");
        jdbcTemplate.update("delete from users");
    }

    @Test
    void leadCreatesProjectAndBecomesItsLeadMember() throws Exception {
        Account lead = account("lead@example.com", "LEAD");

        MvcResult created = mockMvc.perform(post("/api/v1/projects")
                        .header("Authorization", bearer(lead.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"DevSync API","description":"Remote development coordination"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("DevSync API"))
                .andReturn();

        UUID projectId = uuid(created, "id");

        mockMvc.perform(get("/api/v1/projects")
                        .header("Authorization", bearer(lead.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(projectId.toString()));

        mockMvc.perform(get("/api/v1/projects/{projectId}/members", projectId)
                        .header("Authorization", bearer(lead.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(lead.id().toString()))
                .andExpect(jsonPath("$[0].membershipRole").value("LEAD"));
    }

    @Test
    void developerCannotCreateProject() throws Exception {
        Account developer = account("dev@example.com", "DEVELOPER");

        mockMvc.perform(post("/api/v1/projects")
                        .header("Authorization", bearer(developer.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Forbidden","description":"No access"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("project_creation_forbidden"));
    }

    @Test
    void projectLeadAddsMemberWhoCanListAssignedProject() throws Exception {
        Account lead = account("lead@example.com", "LEAD");
        Account developer = account("dev@example.com", "DEVELOPER");
        UUID projectId = createProject(lead);

        mockMvc.perform(post("/api/v1/projects/{projectId}/members", projectId)
                        .header("Authorization", bearer(lead.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MemberPayload(developer.id(), "MEMBER"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(developer.id().toString()));

        mockMvc.perform(get("/api/v1/projects")
                        .header("Authorization", bearer(developer.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(projectId.toString()));

        mockMvc.perform(get("/api/v1/projects/{projectId}/members", projectId)
                        .header("Authorization", bearer(developer.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void duplicateMembershipIsRejected() throws Exception {
        Account lead = account("lead@example.com", "LEAD");
        Account developer = account("dev@example.com", "DEVELOPER");
        UUID projectId = createProject(lead);
        addMember(lead, projectId, developer.id());

        mockMvc.perform(post("/api/v1/projects/{projectId}/members", projectId)
                        .header("Authorization", bearer(lead.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MemberPayload(developer.id(), "MEMBER"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("membership_already_exists"));
    }

    @Test
    void outsiderCannotDiscoverProjectMembership() throws Exception {
        Account lead = account("lead@example.com", "LEAD");
        Account outsider = account("outsider@example.com", "DEVELOPER");
        UUID projectId = createProject(lead);

        mockMvc.perform(get("/api/v1/projects/{projectId}/members", projectId)
                        .header("Authorization", bearer(outsider.token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("project_access_denied"));

        mockMvc.perform(get("/api/v1/projects/{projectId}/members", UUID.randomUUID())
                        .header("Authorization", bearer(outsider.token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("project_access_denied"));
    }

    @Test
    void adminListsUsersAndChangesGlobalRole() throws Exception {
        Account admin = account("admin@example.com", "ADMIN");
        Account developer = account("dev@example.com", "DEVELOPER");

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", bearer(admin.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(patch("/api/v1/users/{userId}/role", developer.id())
                        .header("Authorization", bearer(admin.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"LEAD\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("LEAD"));

        mockMvc.perform(delete("/api/v1/projects/{projectId}/members/{userId}", UUID.randomUUID(), developer.id())
                        .header("Authorization", bearer(admin.token())))
                .andExpect(status().isNotFound());
    }

    private Account account(String email, String role) throws Exception {
        MvcResult registered = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterPayload(
                                email,
                                "StrongPass123!",
                                email.substring(0, email.indexOf('@'))))))
                .andExpect(status().isCreated())
                .andReturn();
        UUID id = uuid(registered, "id");
        jdbcTemplate.update("update users set role = ? where id = ?", role, id);

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginPayload(email, "StrongPass123!"))))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(login.getResponse().getContentAsString()).path("accessToken").asText();
        return new Account(id, token);
    }

    private UUID createProject(Account lead) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/projects")
                        .header("Authorization", bearer(lead.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"DevSync\",\"description\":\"MVP\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return uuid(result, "id");
    }

    private void addMember(Account lead, UUID projectId, UUID userId) throws Exception {
        mockMvc.perform(post("/api/v1/projects/{projectId}/members", projectId)
                        .header("Authorization", bearer(lead.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MemberPayload(userId, "MEMBER"))))
                .andExpect(status().isCreated());
    }

    private UUID uuid(MvcResult result, String field) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return UUID.fromString(json.path(field).asText());
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record Account(UUID id, String token) {
    }

    private record RegisterPayload(String email, String password, String displayName) {
    }

    private record LoginPayload(String email, String password) {
    }

    private record MemberPayload(UUID userId, String membershipRole) {
    }
}
