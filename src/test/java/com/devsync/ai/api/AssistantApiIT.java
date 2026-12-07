package com.devsync.ai.api;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.time.Instant; import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import tools.jackson.databind.ObjectMapper;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class AssistantApiIT{
 @Autowired MockMvc mvc;@Autowired ObjectMapper mapper;@Autowired JdbcTemplate jdbc;
 @BeforeEach void clean(){jdbc.update("delete from ai_interactions");jdbc.update("delete from technical_decisions");jdbc.update("delete from daily_updates");jdbc.update("delete from task_activities");jdbc.update("delete from tasks");jdbc.update("delete from project_members");jdbc.update("delete from projects");jdbc.update("delete from users");}
 @Test void answersFromAuthorizedProjectWithTypedSourcesAndSupportsReboarding()throws Exception{
  Account lead=account("lead@example.com","LEAD");UUID project=project(lead);UUID other=project(lead);UUID decision=UUID.randomUUID();UUID foreign=UUID.randomUUID();UUID task=UUID.randomUUID();UUID daily=UUID.randomUUID();Instant now=Instant.now();java.time.LocalDate today=now.atZone(java.time.ZoneOffset.UTC).toLocalDate();
  jdbc.update("insert into technical_decisions(id,project_id,title,context,alternatives,decision,justification,created_by,created_at,updated_at) values(?,?,?,?,?,?,?,?,?,?)",decision,project,"Base de datos","Elegir persistencia","MySQL","PostgreSQL","Mejor concurrencia",lead.id(),now,now);
  jdbc.update("insert into technical_decisions(id,project_id,title,context,alternatives,decision,justification,created_by,created_at,updated_at) values(?,?,?,?,?,?,?,?,?,?)",foreign,other,"Buscador","Elegir motor","Elastic","MongoDB","Externo",lead.id(),now,now);
  jdbc.update("insert into tasks(id,project_id,title,description,task_type,acceptance_criteria,priority,status,created_by,version,created_at,updated_at) values(?,?,?,?,?,?,?,?,?,?,?,?)",task,project,"Implementar permisos","Asegurar endpoints","FEATURE","Outsider recibe 403","HIGH","IN_PROGRESS",lead.id(),0,now,now);
  jdbc.update("insert into daily_updates(id,project_id,user_id,update_date,completed_work,planned_work,blockers,support_needed,created_at,updated_at) values(?,?,?,?,?,?,?,?,?,?)",daily,project,lead.id(),today.minusDays(1),"Implementé JWT","Completar permisos","Falta secreto de producción","Ayuda de DevOps",now,now);
  mvc.perform(post("/api/v1/projects/{id}/assistant/questions",project).header("Authorization",bearer(lead.token())).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"¿Qué base de datos PostgreSQL decidimos?\"}"))
   .andExpect(status().isOk()).andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("PostgreSQL"))).andExpect(jsonPath("$.sources[0].type").value("TECHNICAL_DECISION")).andExpect(jsonPath("$.sources[0].id").value(decision.toString()));
  mvc.perform(post("/api/v1/projects/{id}/assistant/questions",project).header("Authorization",bearer(lead.token())).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"¿Qué decidimos sobre MongoDB?\"}"))
   .andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("Información insuficiente en el contexto autorizado.")).andExpect(jsonPath("$.sources.length()").value(0));
  mvc.perform(post("/api/v1/projects/{id}/assistant/questions",project).header("Authorization",bearer(lead.token())).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"¿Qué bloqueo existe por el secreto?\"}"))
   .andExpect(status().isOk()).andExpect(jsonPath("$.sources[0].type").value("DAILY_UPDATE")).andExpect(jsonPath("$.sources[0].id").value(daily.toString()));
  mvc.perform(get("/api/v1/projects/{id}/assistant/reboarding-summaries?from=" + today.minusDays(1) + "&to=" + today,project).header("Authorization",bearer(lead.token())))
   .andExpect(status().isOk()).andExpect(jsonPath("$.summary").value(org.hamcrest.Matchers.containsString("PostgreSQL"))).andExpect(jsonPath("$.summary").value(org.hamcrest.Matchers.containsString("Implementar permisos"))).andExpect(jsonPath("$.sources.length()").value(3));
 }
 private Account account(String e,String role)throws Exception{MvcResult r=mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\""+e+"\",\"password\":\"StrongPass123!\",\"displayName\":\"User\"}")).andExpect(status().isCreated()).andReturn();UUID id=uuid(r,"id");jdbc.update("update users set role=? where id=?",role,id);MvcResult l=mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\""+e+"\",\"password\":\"StrongPass123!\"}")).andExpect(status().isOk()).andReturn();return new Account(id,text(l,"accessToken"));}
 private UUID project(Account a)throws Exception{MvcResult r=mvc.perform(post("/api/v1/projects").header("Authorization",bearer(a.token())).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"P "+UUID.randomUUID()+"\",\"description\":\"MVP\"}")).andExpect(status().isCreated()).andReturn();return uuid(r,"id");}
 private String text(MvcResult r,String f)throws Exception{return mapper.readTree(r.getResponse().getContentAsString()).path(f).asText();}private UUID uuid(MvcResult r,String f)throws Exception{return UUID.fromString(text(r,f));}private String bearer(String t){return "Bearer "+t;}private record Account(UUID id,String token){}
}
