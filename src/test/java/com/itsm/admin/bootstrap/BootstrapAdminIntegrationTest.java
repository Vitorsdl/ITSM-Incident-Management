package com.itsm.admin.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import com.itsm.incident.domain.UserRole;
import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.repository.IncidentUserRepository;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("integration")
@TestPropertySource(properties = "itsm.bootstrap-admin.enabled=true")
@Testcontainers
class BootstrapAdminIntegrationTest {

    private static final String INITIAL_PASSWORD = "temporary-bootstrap-" + UUID.randomUUID() + "-A9!";
    private static final String INITIAL_USERNAME = "bootstrap-" + UUID.randomUUID();
    private static final String INITIAL_EMAIL = "bootstrap-" + UUID.randomUUID() + "@example.test";

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configureDatabaseAndBootstrap(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("itsm.bootstrap-admin.username", () -> INITIAL_USERNAME);
        registry.add("itsm.bootstrap-admin.email", () -> INITIAL_EMAIL);
        registry.add("itsm.bootstrap-admin.display-name", () -> "Initial Administrator");
        registry.add("itsm.bootstrap-admin.password", () -> INITIAL_PASSWORD);
    }

    @Autowired
    private IncidentUserRepository userRepository;

    @Autowired
    private BootstrapAdminProperties properties;

    @Autowired
    private BootstrapAdminService bootstrapAdminService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void provisionsExactlyOneHashedAdministratorOnAnEmptyDatabase() {
        assertThat(userRepository.count()).isEqualTo(1);
        IncidentUser admin = userRepository.findAll().getFirst();
        assertThat(admin.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(admin.getPasswordHash()).isNotEqualTo(INITIAL_PASSWORD);
        assertThat(passwordEncoder.matches(INITIAL_PASSWORD, admin.getPasswordHash())).isTrue();

        bootstrapAdminService.provisionIfEmpty(properties);

        assertThat(userRepository.count()).isEqualTo(1);
    }

    @Test
    @Transactional
    void doesNotCreateAnAdministratorWhenAnyUserAlreadyExists() {
        userRepository.deleteAll();
        IncidentUser existingUser = userRepository.save(new IncidentUser(
            UUID.randomUUID(),
            "existing-user-" + UUID.randomUUID(),
            UUID.randomUUID() + "@example.test",
            "Existing User",
            passwordEncoder.encode("existing-test-password"),
            UserRole.USER,
            true
        ));

        bootstrapAdminService.provisionIfEmpty(properties);

        assertThat(userRepository.count()).isEqualTo(1);
        assertThat(userRepository.findById(existingUser.getId()).orElseThrow().getRole()).isEqualTo(UserRole.USER);
    }
}
