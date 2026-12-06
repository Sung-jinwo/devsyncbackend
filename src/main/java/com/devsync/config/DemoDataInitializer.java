package com.devsync.config;

import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.devsync.identity.application.AuthService;
import com.devsync.identity.domain.Role;
import com.devsync.identity.domain.UserEntity;
import com.devsync.identity.persistence.UserRepository;
import com.devsync.project.application.ProjectService;
import com.devsync.project.domain.MembershipRole;

/**
 * Datos de demostración para desarrollo y demos.
 *
 * <p>Sólo se activa con el perfil {@code demo}: {@code --spring.profiles.active=demo}.
 * Nunca se ejecuta con el perfil por defecto, de modo que no puede crear
 * usuarios en un entorno real por accidente.
 *
 * <p>La siembra es idempotente: si el correo o el proyecto ya existen, se
 * reutilizan en lugar de duplicarse.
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
    private final String password;

    public DemoDataInitializer(
            UserRepository users,
            AuthService auth,
            ProjectService projects,
            @Value("${devsync.demo.password:DevSync12345!}") String password) {
        this.users = users;
        this.auth = auth;
        this.projects = projects;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureUser(ADMIN_EMAIL, "Ada Admin", Role.ADMIN);
        UUID lead = ensureUser(LEAD_EMAIL, "Lia Lead", Role.LEAD);
        UUID developer = ensureUser(DEVELOPER_EMAIL, "Dev Developer", Role.DEVELOPER);
        ensureProject(lead, developer);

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

    private void ensureProject(UUID leadId, UUID developerId) {
        boolean exists = projects.list(leadId).stream()
                .anyMatch(project -> PROJECT_NAME.equals(project.name()));
        if (exists) {
            return;
        }
        // El creador del proyecto queda registrado como LEAD automáticamente.
        UUID projectId = projects.create(leadId, PROJECT_NAME,
                "Proyecto de demostración para probar la API de DevSync.").id();
        projects.addMember(leadId, projectId, developerId, MembershipRole.MEMBER);
        LOG.info("Proyecto de demostración '{}' creado", PROJECT_NAME);
    }
}
