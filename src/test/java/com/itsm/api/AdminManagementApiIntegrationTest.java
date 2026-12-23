package com.itsm.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.itsm.incident.domain.UserRole;
import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.repository.IncidentUserRepository;
import com.itsm.security.JwtService;

import java.util.List;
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
class AdminManagementApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IncidentUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    private IncidentUser admin;
    private IncidentUser requester;
    private String adminToken;
    private String requesterToken;

    @BeforeEach
    void createAdministrativeAndRegularActors() {
        String unique = UUID.randomUUID().toString();
        admin = saveUser("admin-" + unique, UserRole.ADMIN);
        requester = saveUser("requester-" + unique, UserRole.USER);
        adminToken = jwtService.issueToken(admin.getUsername());
        requesterToken = jwtService.issueToken(requester.getUsername());
    }

    @Test
    void onlyAdministratorsCanProvisionTeamsCategoriesAndUsers() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/admin/users")
                .header("Authorization", "Bearer " + requesterToken))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/admin/users")
                .header("Authorization", "Bearer " + requesterToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userRequest("self-admin", "ADMIN", List.of())))
            .andExpect(status().isForbidden());

        String teamResponse = mockMvc.perform(post("/api/v1/admin/teams")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("name", "Workplace " + UUID.randomUUID()))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.active").value(true))
            .andReturn()
            .getResponse()
            .getContentAsString();
        String teamId = objectMapper.readTree(teamResponse).get("id").asText();

        String categoryResponse = mockMvc.perform(post("/api/v1/admin/categories")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "name", "Workstation " + UUID.randomUUID(),
                    "teamId", teamId
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.teamId").value(teamId))
            .andExpect(jsonPath("$.teamName").isNotEmpty())
            .andReturn()
            .getResponse()
            .getContentAsString();
        String categoryId = objectMapper.readTree(categoryResponse).get("id").asText();

        String userResponse = mockMvc.perform(post("/api/v1/admin/users")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userRequest("technician-" + UUID.randomUUID(), "TECHNICIAN", List.of(teamId))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.role").value("TECHNICIAN"))
            .andExpect(jsonPath("$.teamIds[0]").value(teamId))
            .andExpect(jsonPath("$.password").doesNotExist())
            .andExpect(jsonPath("$.passwordHash").doesNotExist())
            .andReturn()
            .getResponse()
            .getContentAsString();
        JsonNode createdUser = objectMapper.readTree(userResponse);

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "username", createdUser.get("username").asText(),
                    "password", "secure-test-password"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("TECHNICIAN"));

        mockMvc.perform(get("/api/v1/categories")
                .header("Authorization", "Bearer " + requesterToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(categoryId));

        mockMvc.perform(get("/api/v1/admin/teams")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(teamId));
    }

    @Test
    void returnsClientErrorsForInvalidProvisioningAndConflictsForDuplicates() throws Exception {
        mockMvc.perform(post("/api/v1/admin/users")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userRequest("short-password", "USER", List.of(), "short")))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/admin/users")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userRequest("technician-no-team", "TECHNICIAN", List.of())))
            .andExpect(status().isBadRequest());

        String teamName = "Duplicate team " + UUID.randomUUID();
        String teamBody = objectMapper.writeValueAsString(Map.of("name", teamName));
        mockMvc.perform(post("/api/v1/admin/teams")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(teamBody))
            .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/admin/teams")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(teamBody))
            .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/admin/categories")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "name", "Missing team category",
                    "teamId", UUID.randomUUID()
                ))))
            .andExpect(status().isNotFound());
    }

    private String userRequest(String username, String role, List<String> teamIds) throws Exception {
        return userRequest(username, role, teamIds, "secure-test-password");
    }

    private String userRequest(String username, String role, List<String> teamIds, String password) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
            "username", username,
            "email", username + "@example.test",
            "displayName", "Provisioned User",
            "password", password,
            "role", role,
            "teamIds", teamIds
        ));
    }

    private IncidentUser saveUser(String username, UserRole role) {
        return userRepository.save(new IncidentUser(
            UUID.randomUUID(),
            username,
            username + "@example.test",
            username,
            passwordEncoder.encode("test-password"),
            role,
            true
        ));
    }
}
