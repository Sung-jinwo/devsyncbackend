package com.devsync.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.devsync.identity.persistence.UserRepository;

/**
 * El inicializador de demostración sólo debe existir con el perfil {@code demo}.
 * Esta prueba comprueba la garantía de seguridad más importante: sin ese perfil
 * no se crea ningún usuario de prueba.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DemoDataInitializerDisabledIT {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private UserRepository users;

    @Test
    void initializerIsNotRegisteredWithoutTheDemoProfile() {
        assertThat(context.getBeanNamesForType(DemoDataInitializer.class)).isEmpty();
    }

    @Test
    void noDemoUsersExistWithoutTheDemoProfile() {
        assertThat(users.findByEmail(DemoDataInitializer.ADMIN_EMAIL)).isEmpty();
        assertThat(users.findByEmail(DemoDataInitializer.LEAD_EMAIL)).isEmpty();
        assertThat(users.findByEmail(DemoDataInitializer.DEVELOPER_EMAIL)).isEmpty();
    }
}
