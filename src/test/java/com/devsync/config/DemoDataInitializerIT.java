package com.devsync.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.devsync.ai.application.AssistantService;
import com.devsync.daily.application.DailyService;
import com.devsync.decision.application.DecisionService;
import com.devsync.identity.domain.Role;
import com.devsync.identity.domain.UserEntity;
import com.devsync.identity.persistence.UserRepository;
import com.devsync.project.application.ProjectService;
import com.devsync.project.domain.MembershipRole;
import com.devsync.task.application.TaskService;
import com.devsync.task.domain.TaskStatus;

/**
 * Verifica la siembra de datos de demostración: crea los usuarios, el proyecto
 * y el contexto (decisiones, tareas y dailies) esperados, y es idempotente.
 *
 * <p>Usa una base de datos en memoria propia para no contaminar la que
 * comparten el resto de pruebas de integración.
 */
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:devsync_demo;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles({ "test", "demo" })
@Transactional
class DemoDataInitializerIT {

    @Autowired
    private DemoDataInitializer initializer;

    @Autowired
    private UserRepository users;

    @Autowired
    private ProjectService projects;

    @Autowired
    private PasswordEncoder passwords;

    @Autowired
    private TaskService tasks;

    @Autowired
    private DecisionService decisions;

    @Autowired
    private DailyService dailies;

    @Autowired
    private AssistantService assistant;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    @Test
    void seedsUsersWithTheirRoles() {
        initializer.run(new DefaultApplicationArguments());

        UserEntity admin = users.findByEmail(DemoDataInitializer.ADMIN_EMAIL).orElseThrow();
        UserEntity lead = users.findByEmail(DemoDataInitializer.LEAD_EMAIL).orElseThrow();
        UserEntity developer = users.findByEmail(DemoDataInitializer.DEVELOPER_EMAIL).orElseThrow();

        assertThat(admin.role()).isEqualTo(Role.ADMIN);
        assertThat(lead.role()).isEqualTo(Role.LEAD);
        assertThat(developer.role()).isEqualTo(Role.DEVELOPER);
        assertThat(passwords.matches("DevSync12345!", admin.passwordHash())).isTrue();
    }

    @Test
    void seedsProjectOwnedByTheLeadWithTheDeveloperAsMember() {
        initializer.run(new DefaultApplicationArguments());

        UUID leadId = users.findByEmail(DemoDataInitializer.LEAD_EMAIL).orElseThrow().id();
        UUID developerId = users.findByEmail(DemoDataInitializer.DEVELOPER_EMAIL).orElseThrow().id();

        var project = projects.list(leadId).stream()
                .filter(candidate -> DemoDataInitializer.PROJECT_NAME.equals(candidate.name()))
                .findFirst()
                .orElseThrow();

        var members = projects.listMembers(leadId, project.id());
        assertThat(members).extracting(member -> member.membershipRole())
                .containsExactlyInAnyOrder(MembershipRole.LEAD, MembershipRole.MEMBER);
        assertThat(members).extracting(member -> member.userId())
                .containsExactlyInAnyOrder(leadId, developerId);
    }

    @Test
    void isIdempotent() {
        initializer.run(new DefaultApplicationArguments());
        initializer.run(new DefaultApplicationArguments());

        assertThat(users.findByEmail(DemoDataInitializer.LEAD_EMAIL)).isPresent();
        UUID leadId = users.findByEmail(DemoDataInitializer.LEAD_EMAIL).orElseThrow().id();
        long matching = projects.list(leadId).stream()
                .filter(candidate -> DemoDataInitializer.PROJECT_NAME.equals(candidate.name()))
                .count();
        assertThat(matching).isEqualTo(1);
    }

    @Test
    void seedsContextForTheAssistant() {
        initializer.run(new DefaultApplicationArguments());

        UUID leadId = users.findByEmail(DemoDataInitializer.LEAD_EMAIL).orElseThrow().id();
        UUID projectId = demoProjectId(leadId);

        assertThat(decisions.list(leadId, projectId)).hasSize(3);
        assertThat(tasks.list(leadId, projectId)).hasSize(5);
        assertThat(dailies.list(leadId, projectId, null)).hasSize(2);
    }

    @Test
    void seedsTasksAcrossEveryStatus() {
        initializer.run(new DefaultApplicationArguments());

        UUID leadId = users.findByEmail(DemoDataInitializer.LEAD_EMAIL).orElseThrow().id();
        UUID projectId = demoProjectId(leadId);

        assertThat(tasks.list(leadId, projectId))
                .extracting(TaskService.TaskView::status)
                .containsExactlyInAnyOrder(TaskStatus.PENDING, TaskStatus.IN_PROGRESS, TaskStatus.BLOCKED,
                        TaskStatus.IN_REVIEW, TaskStatus.COMPLETED);
    }

    @Test
    void seededContextAnswersAssistantQuestions() {
        initializer.run(new DefaultApplicationArguments());

        UUID leadId = users.findByEmail(DemoDataInitializer.LEAD_EMAIL).orElseThrow().id();
        UUID projectId = demoProjectId(leadId);

        var database = assistant.answer(leadId, projectId, "¿qué base de datos usamos?");
        assertThat(database.answer()).contains("PostgreSQL");
        assertThat(database.sources()).isNotEmpty();

        var blocker = assistant.answer(leadId, projectId, "¿qué bloqueo hay?");
        assertThat(blocker.answer()).containsIgnoringCase("bloqueo").contains("secreto");
        assertThat(blocker.sources()).isNotEmpty();
    }

    @Test
    void contextSeedingIsIdempotent() {
        initializer.run(new DefaultApplicationArguments());
        initializer.run(new DefaultApplicationArguments());

        UUID leadId = users.findByEmail(DemoDataInitializer.LEAD_EMAIL).orElseThrow().id();
        UUID projectId = demoProjectId(leadId);

        assertThat(decisions.list(leadId, projectId)).hasSize(3);
        assertThat(tasks.list(leadId, projectId)).hasSize(5);
        assertThat(dailies.list(leadId, projectId, null)).hasSize(2);
    }

    @Test
    void respectsAnExistingTaskThatCannotReachTheSeedState() {
        UUID leadId = users.findByEmail(DemoDataInitializer.LEAD_EMAIL).orElseThrow().id();
        UUID projectId = demoProjectId(leadId);
        UUID taskId = tasks.list(leadId, projectId).stream()
                .filter(task -> "Configurar despliegue en Railway".equals(task.title()))
                .findFirst()
                .orElseThrow()
                .id();
        jdbc.update("update tasks set status = 'COMPLETED' where id = ?", taskId);
        entityManager.flush();
        entityManager.clear();

        initializer.run(new DefaultApplicationArguments());

        assertThat(tasks.list(leadId, projectId))
                .filteredOn(task -> task.id().equals(taskId))
                .extracting(TaskService.TaskView::status)
                .containsExactly(TaskStatus.COMPLETED);
    }

    private UUID demoProjectId(UUID leadId) {
        return projects.list(leadId).stream()
                .filter(candidate -> DemoDataInitializer.PROJECT_NAME.equals(candidate.name()))
                .findFirst()
                .orElseThrow()
                .id();
    }
}
