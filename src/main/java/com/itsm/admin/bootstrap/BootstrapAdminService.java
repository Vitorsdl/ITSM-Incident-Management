package com.itsm.admin.bootstrap;

import com.itsm.admin.dto.CreateUserRequest;
import com.itsm.incident.domain.UserRole;
import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.repository.IncidentUserRepository;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Validator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BootstrapAdminService {

    private static final Logger LOGGER = LoggerFactory.getLogger(BootstrapAdminService.class);
    private static final long BOOTSTRAP_LOCK_ID = 5_223_194_731L;

    private final IncidentUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final Validator validator;

    public BootstrapAdminService(
        IncidentUserRepository userRepository,
        PasswordEncoder passwordEncoder,
        JdbcTemplate jdbcTemplate,
        Validator validator
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
        this.validator = validator;
    }

    @Transactional
    public void provisionIfEmpty(BootstrapAdminProperties properties) {
        acquireBootstrapLock();
        if (userRepository.count() > 0) {
            LOGGER.info("Initial administrator bootstrap skipped because users already exist");
            return;
        }
        if (properties == null || !properties.enabled()) {
            return;
        }

        CreateUserRequest request = new CreateUserRequest(
            properties.username(),
            properties.email(),
            properties.displayName(),
            properties.password(),
            UserRole.ADMIN,
            Set.of()
        );
        if (!validator.validate(request).isEmpty()
            || request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Initial administrator configuration is incomplete or invalid");
        }

        userRepository.saveAndFlush(new IncidentUser(
            UUID.randomUUID(),
            request.username().trim(),
            request.email().trim().toLowerCase(java.util.Locale.ROOT),
            request.displayName().trim(),
            passwordEncoder.encode(request.password()),
            UserRole.ADMIN,
            true
        ));
        LOGGER.info("Initial administrator provisioned from protected environment configuration");
    }

    private void acquireBootstrapLock() {
        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
            try (var statement = connection.createStatement()) {
                statement.execute("SELECT pg_advisory_xact_lock(" + BOOTSTRAP_LOCK_ID + ")");
            }
            return null;
        });
    }
}
