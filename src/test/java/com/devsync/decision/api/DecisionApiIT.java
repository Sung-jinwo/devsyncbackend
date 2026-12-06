package com.devsync.decision.api;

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

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class DecisionApiIT {
    @Autowired MockMvc mockMvc; @Autowired ObjectMapper mapper; @Autowired JdbcTemplate jdbc;
    @BeforeEach void clean() {
        jdbc.update("delete from technical_decisions"); jdbc.update("delete from project_members");
        jdbc.update("delete from projects"); jdbc.update("delete from users");
    }
    @Test void memberCreatesAndListsCompleteDecisionWhileOutsiderIsForbidden() throws Exception {
        Account lead = account("lead@example.com", "LEAD"); Account member = account("dev@example.com", "DEVELOPER");
        Account outsider = account("out@example.com", "DEVELOPER"); UUID project = project(lead); addMember(lead, project, member.id());
        String body = "{\"title\":\"Usar PostgreSQL\",\"context\":\"Necesitamos concurrencia\",\"alternatives\":\"MySQL, H2\",\"decision\":\"PostgreSQL\",\"justification\":\"Bloqueos e índices maduros\"}";
        MvcResult created = mockMvc.perform(post("/api/v1/projects/{id}/decisions", project).header("Authorization", bearer(member.token()))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.decision").value("PostgreSQL")).andReturn();
        UUID decision = uuid(created, "id");
        mockMvc.perform(get("/api/v1/projects/{id}/decisions", project).header("Authorization", bearer(lead.token())))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(decision.toString()))
                .andExpect(jsonPath("$[0].alternatives").value("MySQL, H2"));
        mockMvc.perform(get("/api/v1/projects/{id}/decisions/{decision}", project, decision).header("Authorization", bearer(outsider.token())))
                .andExpect(status().isForbidden());
    }
    private Account account(String email, String role) throws Exception {
        MvcResult r=mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\""+email+"\",\"password\":\"StrongPass123!\",\"displayName\":\"User\"}" )).andExpect(status().isCreated()).andReturn();
        UUID id=uuid(r,"id"); jdbc.update("update users set role=? where id=?",role,id);
        MvcResult l=mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\""+email+"\",\"password\":\"StrongPass123!\"}" )).andExpect(status().isOk()).andReturn(); return new Account(id,text(l,"accessToken"));
    }
    private UUID project(Account a)throws Exception{MvcResult r=mockMvc.perform(post("/api/v1/projects").header("Authorization",bearer(a.token())).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"P "+UUID.randomUUID()+"\",\"description\":\"MVP\"}")).andExpect(status().isCreated()).andReturn();return uuid(r,"id");}
    private void addMember(Account a,UUID p,UUID u)throws Exception{mockMvc.perform(post("/api/v1/projects/{id}/members",p).header("Authorization",bearer(a.token())).contentType(MediaType.APPLICATION_JSON).content("{\"userId\":\""+u+"\",\"membershipRole\":\"MEMBER\"}")).andExpect(status().isCreated());}
    private String text(MvcResult r,String f)throws Exception{return mapper.readTree(r.getResponse().getContentAsString()).path(f).asText();}
    private UUID uuid(MvcResult r,String f)throws Exception{return UUID.fromString(text(r,f));} private String bearer(String t){return "Bearer "+t;} private record Account(UUID id,String token){}
}
