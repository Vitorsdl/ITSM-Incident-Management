package com.itsm.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.itsm.incident.domain.IncidentPriority;
import com.itsm.incident.domain.UserRole;
import com.itsm.incident.persistence.entity.IncidentCategory;
import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.entity.Team;
import com.itsm.incident.persistence.repository.IncidentCategoryRepository;
import com.itsm.incident.persistence.repository.IncidentUserRepository;
import com.itsm.incident.persistence.repository.TeamRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IncidentUserRepository userRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private IncidentCategoryRepository categoryRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    private IncidentUser user;

    @BeforeEach
    void createActiveUser() {
        userRepository.deleteAll();
        user = userRepository.save(new IncidentUser(
            UUID.randomUUID(),
            "api-user",
            "api-user@example.test",
            "API User",
            passwordEncoder.encode("correct-password"),
            UserRole.USER,
            true
        ));
        categoryRepository.deleteAll();
        teamRepository.deleteAll();
    }

    @Test
    void loginReturnsJwtAndAuthenticatedIncidentRoutesUsePersistedIdentity() throws Exception {
        String loginResponse = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginBody("api-user", "correct-password"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresInSeconds").value(3600))
            .andExpect(jsonPath("$.userId").value(user.getId().toString()))
            .andReturn()
            .getResponse()
            .getContentAsString();
        String token = objectMapper.readTree(loginResponse).get("accessToken").asText();

        mockMvc.perform(get("/api/v1/incidents/" + UUID.randomUUID())
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidCredentialsAndInactiveUsers() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginBody("api-user", "incorrect-password"))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Invalid username or password"));

        userRepository.delete(user);
        userRepository.save(new IncidentUser(
            UUID.randomUUID(),
            "inactive-user",
            "inactive-user@example.test",
            "Inactive User",
            passwordEncoder.encode("correct-password"),
            UserRole.USER,
            false
        ));
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginBody("inactive-user", "correct-password"))))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsMissingInvalidAndExpiredBearerTokens() throws Exception {
        mockMvc.perform(get("/api/v1/incidents/" + UUID.randomUUID()))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/incidents/" + UUID.randomUUID())
                .header("Authorization", "Bearer not-a-jwt"))
            .andExpect(status().isUnauthorized());

        JwtService expiredTokenIssuer = new JwtService(
            "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
            1,
            Clock.fixed(Instant.parse("2020-01-01T00:00:00Z"), ZoneOffset.UTC)
        );
        mockMvc.perform(get("/api/v1/incidents/" + UUID.randomUUID())
                .header("Authorization", "Bearer " + expiredTokenIssuer.issueToken("api-user")))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatedUserCanOpenOwnIncidentButCannotChangePriority() throws Exception {
        Team team = teamRepository.save(new Team(UUID.randomUUID(), "API team", true));
        IncidentCategory category = categoryRepository.save(
            new IncidentCategory(UUID.randomUUID(), "API category", true, team)
        );
        String token = jwtService.issueToken(user.getUsername());

        String incidentResponse = mockMvc.perform(post("/api/v1/incidents")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "title", "API incident",
                    "description", "Opened by authenticated user",
                    "categoryId", category.getId(),
                    "requesterId", UUID.randomUUID(),
                    "priority", "CRITICAL",
                    "status", "CLOSED",
                    "responsibleTeamId", UUID.randomUUID(),
                    "slaDueAt", "2000-01-01T00:00:00Z"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.requesterId").value(user.getId().toString()))
            .andExpect(jsonPath("$.status").value("OPEN"))
            .andExpect(jsonPath("$.priority").value("MEDIUM"))
            .andReturn()
            .getResponse()
            .getContentAsString();
        String incidentId = objectMapper.readTree(incidentResponse).get("id").asText();

        mockMvc.perform(get("/api/v1/incidents/" + incidentId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(incidentId))
            .andExpect(jsonPath("$.title").value("API incident"));

        mockMvc.perform(get("/api/v1/incidents")
                .param("status", "OPEN")
                .param("page", "0")
                .param("size", "10")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].id").value(incidentId));

        mockMvc.perform(get("/api/v1/incidents")
                .param("page", "-1")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.path").value("/api/v1/incidents"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
                    "/api/v1/incidents/" + incidentId + "/priority"
                )
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ChangePriorityBody(IncidentPriority.HIGH))))
            .andExpect(status().isForbidden());
    }

    private record LoginBody(String username, String password) {
    }

    private record ChangePriorityBody(IncidentPriority priority) {
    }
}
