package com.devsync;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.UUID;
import org.junit.jupiter.api.*; import org.springframework.beans.factory.annotation.Autowired; import org.springframework.boot.test.context.SpringBootTest; import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc; import org.springframework.http.MediaType; import org.springframework.jdbc.core.JdbcTemplate; import org.springframework.test.context.ActiveProfiles; import org.springframework.test.web.servlet.*; import tools.jackson.databind.ObjectMapper;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class DevSyncJourneyIT{
 @Autowired MockMvc mvc;@Autowired ObjectMapper mapper;@Autowired JdbcTemplate jdbc;
 @BeforeEach void clean(){jdbc.update("delete from ai_interactions");jdbc.update("delete from duplicate_reviews");jdbc.update("delete from technical_decisions");jdbc.update("delete from daily_updates");jdbc.update("delete from task_activities");jdbc.update("delete from task_blockers");jdbc.update("delete from task_dependencies");jdbc.update("delete from tasks");jdbc.update("delete from project_members");jdbc.update("delete from projects");jdbc.update("delete from users");}
 @Test void coreJourneyAndApiContractAreExecutable()throws Exception{
  MvcResult reg=mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"lead@example.com\",\"password\":\"StrongPass123!\",\"displayName\":\"Lead\"}")).andExpect(status().isCreated()).andReturn();UUID user=uuid(reg,"id");jdbc.update("update users set role='LEAD' where id=?",user);
  MvcResult login=mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"lead@example.com\",\"password\":\"StrongPass123!\"}")).andExpect(status().isOk()).andReturn();String token=text(login,"accessToken");
  MvcResult p=mvc.perform(post("/api/v1/projects").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"DevSync MVP\",\"description\":\"Flujo completo\"}")).andExpect(status().isCreated()).andReturn();UUID project=uuid(p,"id");
  mvc.perform(post("/api/v1/projects/{id}/tasks",project).header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Implementar flujo principal\",\"description\":\"Backend\",\"taskType\":\"FEATURE\",\"acceptanceCriteria\":\"API verificada\",\"priority\":\"HIGH\",\"dependencyIds\":[]}" )).andExpect(status().isCreated());
  mvc.perform(get("/api/v1/projects/{id}/indicators",project).header("Authorization","Bearer "+token)).andExpect(status().isOk()).andExpect(jsonPath("$.totalTasks").value(1)).andExpect(jsonPath("$.byStatus.PENDING").value(1));
  mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(jsonPath("$.info.title").value("DevSync API")).andExpect(jsonPath("$.components.securitySchemes.bearerAuth").exists());
 }
 private String text(MvcResult r,String f)throws Exception{return mapper.readTree(r.getResponse().getContentAsString()).path(f).asText();}private UUID uuid(MvcResult r,String f)throws Exception{return UUID.fromString(text(r,f));}
}
