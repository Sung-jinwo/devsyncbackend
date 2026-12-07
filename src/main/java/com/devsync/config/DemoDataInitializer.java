package com.devsync.config;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.devsync.daily.application.DailyService;
import com.devsync.decision.application.DecisionService;
import com.devsync.identity.application.AuthService;
import com.devsync.identity.domain.Role;
import com.devsync.identity.domain.UserEntity;
import com.devsync.identity.persistence.UserRepository;
import com.devsync.project.application.ProjectService;
import com.devsync.project.domain.MembershipRole;
import com.devsync.task.application.TaskService;
import com.devsync.task.domain.TaskPriority;
import com.devsync.task.domain.TaskStatus;
import com.devsync.task.domain.TaskType;

/**
 * Datos de demostración para desarrollo y demos.
 *
 * <p>Sólo se activa con el perfil {@code demo}: {@code --spring.profiles.active=demo}.
 * Nunca se ejecuta con el perfil por defecto, de modo que no puede crear
 * usuarios en un entorno real por accidente.
 *
 * <p>La siembra es idempotente: si un usuario, proyecto, tarea, decisión o
 * daily ya existe, se reutiliza en lugar de duplicarse. Además de usuarios y
 * proyecto, crea contexto (decisiones, tareas y dailies) para que el asistente
 * tenga sobre qué responder.
 */
@Component
@Profile("demo")
public class DemoDataInitializer implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(DemoDataInitializer.class);

    static final String ADMIN_EMAIL = "admin@devsync.local";
    static final String LEAD_EMAIL = "lead@devsync.local";
    static final String DEVELOPER_EMAIL = "developer@devsync.local";
    static final String PROJECT_NAME = "DevSync Demo";

    private final UserRepository users;
    private final AuthService auth;
    private final ProjectService projects;
    private final TaskService taskService;
    private final DecisionService decisionService;
    private final DailyService dailyService;
    private final String password;

    public DemoDataInitializer(
            UserRepository users,
            AuthService auth,
            ProjectService projects,
            TaskService taskService,
            DecisionService decisionService,
            DailyService dailyService,
            @Value("${devsync.demo.password:DevSync12345!}") String password) {
        this.users = users;
        this.auth = auth;
        this.projects = projects;
        this.taskService = taskService;
        this.decisionService = decisionService;
        this.dailyService = dailyService;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureUser(ADMIN_EMAIL, "Ada Admin", Role.ADMIN);
        UUID lead = ensureUser(LEAD_EMAIL, "Lia Lead", Role.LEAD);
        UUID developer = ensureUser(DEVELOPER_EMAIL, "Dev Developer", Role.DEVELOPER);
        UUID project = ensureProject(lead, developer);

        seedDecisions(lead, project);
        seedTasks(lead, developer, project);
        seedDailies(lead, developer, project);

        LOG.warn("Perfil 'demo' activo: datos de prueba listos. "
                + "Usuarios: {} (ADMIN), {} (LEAD), {} (DEVELOPER). Contraseña: {}",
                ADMIN_EMAIL, LEAD_EMAIL, DEVELOPER_EMAIL, password);
    }

    private UUID ensureUser(String email, String displayName, Role role) {
        Optional<UserEntity> existing = users.findByEmail(email);
        if (existing.isPresent()) {
            return existing.get().id();
        }
        UUID id = auth.register(email, password, displayName).id();
        users.findById(id).ifPresent(user -> user.changeRole(role));
        return id;
    }

    private UUID ensureProject(UUID leadId, UUID developerId) {
        Optional<ProjectService.ProjectView> existing = projects.list(leadId).stream()
                .filter(project -> PROJECT_NAME.equals(project.name()))
                .findFirst();
        if (existing.isPresent()) {
            UUID projectId = existing.get().id();
            boolean developerIsMember = projects.listMembers(leadId, projectId).stream()
                    .anyMatch(member -> member.userId().equals(developerId));
            if (!developerIsMember) {
                projects.addMember(leadId, projectId, developerId, MembershipRole.MEMBER);
            }
            return projectId;
        }
        // El creador del proyecto queda registrado como LEAD automáticamente.
        UUID projectId = projects.create(leadId, PROJECT_NAME,
                "Proyecto de demostración para probar la API de DevSync.").id();
        projects.addMember(leadId, projectId, developerId, MembershipRole.MEMBER);
        LOG.info("Proyecto de demostración '{}' creado", PROJECT_NAME);
        return projectId;
    }

    private void seedDecisions(UUID leadId, UUID projectId) {
        Set<String> existing = decisionService.list(leadId, projectId).stream()
                .map(DecisionService.DecisionView::title)
                .collect(Collectors.toSet());
        for (DecisionSeed seed : demoDecisions()) {
            if (existing.contains(seed.title())) {
                continue;
            }
            decisionService.create(leadId, projectId, new DecisionService.DecisionCommand(
                    seed.title(), seed.context(), seed.alternatives(), seed.decision(), seed.justification()));
            LOG.info("Decisión de demostración '{}' creada", seed.title());
        }
    }

    private List<DecisionSeed> demoDecisions() {
        return List.of(
                new DecisionSeed("Base de datos", "Persistencia del MVP", "H2, PostgreSQL, MongoDB",
                        "PostgreSQL", "Mejor concurrencia y soporte de JSONB"),
                new DecisionSeed("Autenticación", "Autorización entre frontend y API",
                        "Sesiones en servidor, JWT", "JWT con HMAC-SHA256",
                        "API stateless sin sesiones en el servidor"),
                new DecisionSeed("Despliegue", "Hosting del backend", "Render, Fly.io, Railway",
                        "Railway con Railpack", "Builds automáticos y Postgres gestionado"));
    }

    private void seedTasks(UUID leadId, UUID developerId, UUID projectId) {
        Map<String, TaskService.TaskView> existing = taskService.list(leadId, projectId).stream()
                .collect(Collectors.toMap(TaskService.TaskView::title, Function.identity(), (left, right) -> left));
        LocalDate dueDate = LocalDate.now(ZoneOffset.UTC).plusDays(7);

        UUID login = ensureTask(leadId, projectId, existing, new TaskSeed(
                "Implementar login con JWT",
                "Exponer /api/v1/auth/login y /api/v1/auth/register con tokens firmados.",
                TaskType.FEATURE, "El login devuelve un token válido", TaskPriority.HIGH, developerId, dueDate));
        UUID schema = ensureTask(leadId, projectId, existing, new TaskSeed(
                "Diseñar el esquema de tareas",
                "Definir tablas, estados y transiciones del flujo de tareas.",
                TaskType.FEATURE, "El esquema cubre estados y bloqueos", TaskPriority.MEDIUM, developerId, dueDate));
        UUID deploy = ensureTask(leadId, projectId, existing, new TaskSeed(
                "Configurar despliegue en Railway",
                "Publicar backend y base de datos con las variables de entorno de producción.",
                TaskType.FEATURE, "El healthcheck responde 200 en producción", TaskPriority.HIGH, developerId, dueDate));
        UUID tests = ensureTask(leadId, projectId, existing, new TaskSeed(
                "Escribir las pruebas de integración",
                "Cubrir autenticación, proyectos, tareas y asistente con MockMvc.",
                TaskType.TESTING, "La suite completa pasa en verde", TaskPriority.MEDIUM, leadId, dueDate));
        UUID docs = ensureTask(leadId, projectId, existing, new TaskSeed(
                "Documentar la API con OpenAPI",
                "Publicar /swagger-ui con los endpoints y sus esquemas.",
                TaskType.DOCUMENTATION, "Swagger UI muestra todos los endpoints", TaskPriority.LOW, leadId, dueDate));

        ensureStatus(leadId, projectId, login, TaskStatus.PENDING, null);
        ensureStatus(leadId, projectId, schema, TaskStatus.IN_PROGRESS, null);
        ensureStatus(leadId, projectId, deploy, TaskStatus.BLOCKED, "Falta el secreto de producción");
        ensureStatus(leadId, projectId, tests, TaskStatus.IN_REVIEW, null);
        ensureStatus(leadId, projectId, docs, TaskStatus.COMPLETED, null);
    }

    private UUID ensureTask(UUID leadId, UUID projectId,
            Map<String, TaskService.TaskView> existing, TaskSeed seed) {
        TaskService.TaskView view = existing.get(seed.title());
        if (view != null) {
            return view.id();
        }
        UUID taskId = taskService.create(leadId, projectId, new TaskService.TaskCommand(
                seed.title(), seed.description(), seed.type(), seed.criteria(), seed.priority(),
                seed.assigneeId(), seed.dueDate(), null, null, List.of())).id();
        LOG.info("Tarea de demostración '{}' creada", seed.title());
        return taskId;
    }

    private void ensureStatus(UUID leadId, UUID projectId, UUID taskId, TaskStatus desired, String blockReason) {
        TaskStatus current = statusOf(leadId, projectId, taskId);
        for (int step = 0; step < 4 && current != desired; step++) {
            TaskStatus next = nextToward(current, desired);
            if (next == null) {
                LOG.warn("La tarea {} está en {} y no puede llegar a {}: se respeta el estado existente",
                        taskId, current, desired);
                return;
            }
            if (next == TaskStatus.BLOCKED) {
                taskService.block(leadId, projectId, taskId, blockReason, null);
            } else {
                taskService.changeStatus(leadId, projectId, taskId, next);
            }
            current = next;
        }
        if (current != desired) {
            LOG.warn("No se alcanzó el estado {} para la tarea {}; se queda en {}", desired, taskId, current);
        }
    }

    private TaskStatus nextToward(TaskStatus current, TaskStatus desired) {
        return switch (current) {
            case PENDING -> TaskStatus.IN_PROGRESS;
            case IN_PROGRESS -> desired == TaskStatus.BLOCKED ? TaskStatus.BLOCKED : TaskStatus.IN_REVIEW;
            case IN_REVIEW -> desired == TaskStatus.IN_PROGRESS ? TaskStatus.IN_PROGRESS : TaskStatus.COMPLETED;
            case BLOCKED, COMPLETED -> null;
        };
    }

    private TaskStatus statusOf(UUID leadId, UUID projectId, UUID taskId) {
        return taskService.list(leadId, projectId).stream()
                .filter(task -> task.id().equals(taskId))
                .map(TaskService.TaskView::status)
                .findFirst()
                .orElseThrow();
    }

    private void seedDailies(UUID leadId, UUID developerId, UUID projectId) {
        LocalDate date = LocalDate.now(ZoneOffset.UTC).minusDays(1);
        Set<String> existing = dailyService.list(leadId, projectId, null).stream()
                .map(update -> update.userId() + "|" + update.updateDate())
                .collect(Collectors.toSet());

        ensureDaily(leadId, projectId, existing, date,
                "Configuré el despliegue y la base de datos",
                "Validar el seed en producción",
                "El secreto JWT no estaba configurado",
                "Revisión de variables de entorno");
        ensureDaily(developerId, projectId, existing, date,
                "Maqueté el tablero de tareas",
                "Conectar el tablero con la API",
                null,
                "Revisión de código");
    }

    private void ensureDaily(UUID userId, UUID projectId, Set<String> existing, LocalDate date,
            String completed, String planned, String blockers, String support) {
        if (existing.contains(userId + "|" + date)) {
            return;
        }
        dailyService.create(userId, projectId,
                new DailyService.DailyCommand(date, completed, planned, blockers, support));
        LOG.info("Daily de demostración creada para {} el {}", userId, date);
    }

    private record DecisionSeed(String title, String context, String alternatives, String decision,
            String justification) {}

    private record TaskSeed(String title, String description, TaskType type, String criteria,
            TaskPriority priority, UUID assigneeId, LocalDate dueDate) {}
}
