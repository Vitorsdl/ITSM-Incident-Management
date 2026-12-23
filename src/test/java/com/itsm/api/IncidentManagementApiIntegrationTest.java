package com.itsm.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.itsm.incident.domain.UserRole;
import com.itsm.incident.persistence.entity.IncidentCategory;
import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.entity.Team;
import com.itsm.incident.persistence.repository.IncidentCategoryRepository;
import com.itsm.incident.persistence.repository.IncidentUserRepository;
import com.itsm.incident.persistence.repository.TeamRepository;
import com.itsm.security.JwtService;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class IncidentManagementApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IncidentUserRepository userRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private IncidentCategoryRepository categoryRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    private IncidentUser requester;
    private IncidentUser manager;
    private IncidentUser admin;
    private IncidentUser technicianA;
    private IncidentUser technicianB;
    private Team teamA;
    private Team teamB;
    private IncidentCategory categoryA;

    @BeforeEach
    void createManagementActorsAndTeams() {
        teamA = teamRepository.save(new Team(UUID.randomUUID(), "Management team A", true));
        teamB = teamRepository.save(new Team(UUID.randomUUID(), "Management team B", true));
        requester = saveUser("management-requester", UserRole.USER);
        manager = saveUser("management-manager", UserRole.MANAGER);
        admin = saveUser("management-admin", UserRole.ADMIN);
        technicianA = saveTechnician("management-technician-a", teamA);
        technicianB = saveTechnician("management-technician-b", teamB);
        categoryA = categoryRepository.save(
            new IncidentCategory(UUID.randomUUID(), "Management category", true, teamA)
        );
    }

    @Test
    void enforcesManagementPermissionsAndAuditsPriorityTeamAndTechnicianChanges() throws Exception {
        String requesterToken = jwtService.issueToken(requester.getUsername());
        String managerToken = jwtService.issueToken(manager.getUsername());
        String adminToken = jwtService.issueToken(admin.getUsername());
        String technicianAToken = jwtService.issueToken(technicianA.getUsername());
        String incidentId = openIncident(requesterToken);

        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/priority")
                .header("Authorization", "Bearer " + requesterToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("priority", "HIGH"))))
            .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/team")
                .header("Authorization", "Bearer " + requesterToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("teamId", teamB.getId()))))
            .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/incidents/" + incidentId + "/technician")
                .header("Authorization", "Bearer " + requesterToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("technicianId", technicianA.getId()))))
            .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/team")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("teamId", teamA.getId()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.responsibleTeamId").value(teamA.getId().toString()));

        Instant beforePriorityChange = Instant.now();
        String priorityResponse = mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/priority")
                .header("Authorization", "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("priority", "HIGH"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.priority").value("HIGH"))
            .andReturn()
            .getResponse()
            .getContentAsString();
        Instant dueAt = Instant.parse(objectMapper.readTree(priorityResponse).get("slaDueAt").asText());
        assertThat(Duration.between(beforePriorityChange, dueAt).toSeconds()).isBetween(14_395L, 14_400L);

        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/team")
                .header("Authorization", "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("teamId", teamB.getId()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.responsibleTeamId").value(teamB.getId().toString()));

        mockMvc.perform(put("/api/v1/incidents/" + incidentId + "/technician")
                .header("Authorization", "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("technicianId", technicianB.getId()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.assignedTechnicianId").value(technicianB.getId().toString()));

        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/team")
                .header("Authorization", "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("teamId", teamA.getId()))))
            .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/team")
                .header("Authorization", "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "teamId", teamA.getId(),
                    "removeTechnicianAssignment", true
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.responsibleTeamId").value(teamA.getId().toString()))
            .andExpect(jsonPath("$.assignedTechnicianId").doesNotExist());

        mockMvc.perform(put("/api/v1/incidents/" + incidentId + "/technician")
                .header("Authorization", "Bearer " + technicianAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("technicianId", technicianA.getId()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.assignedTechnicianId").value(technicianA.getId().toString()));

        mockMvc.perform(get("/api/v1/incidents/" + incidentId + "/history")
                .header("Authorization", "Bearer " + requesterToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(8));

        JsonNode persisted = objectMapper.readTree(mockMvc.perform(get("/api/v1/incidents/" + incidentId)
                .header("Authorization", "Bearer " + requesterToken))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString());
        assertThat(persisted.get("priority").asText()).isEqualTo("HIGH");
        assertThat(persisted.get("responsibleTeamId").asText()).isEqualTo(teamA.getId().toString());
        assertThat(persisted.get("assignedTechnicianId").asText()).isEqualTo(technicianA.getId().toString());

        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/transitions")
                .header("Authorization", "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("targetStatus", "IN_TRIAGE"))))
            .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/transitions")
                .header("Authorization", "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("targetStatus", "IN_PROGRESS"))))
            .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/transitions")
                .header("Authorization", "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "targetStatus", "RESOLVED",
                    "solution", "Issue resolved"
                ))))
            .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/transitions")
                .header("Authorization", "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("targetStatus", "CLOSED"))))
            .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/priority")
                .header("Authorization", "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("priority", "LOW"))))
            .andExpect(status().isConflict());
    }

    private String openIncident(String token) throws Exception {
        String response = mockMvc.perform(post("/api/v1/incidents")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "title", "Management flow",
                    "description", "Exercise incident administration through the API",
                    "categoryId", categoryA.getId()
                ))))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        return objectMapper.readTree(response).get("id").asText();
    }

    private IncidentUser saveUser(String username, UserRole role) {
        return userRepository.save(new IncidentUser(
            UUID.randomUUID(),
            username,
            username + "@example.test",
            username,
            "not-a-real-password",
            role,
            true
        ));
    }

    private IncidentUser saveTechnician(String username, Team team) {
        IncidentUser technician = new IncidentUser(
            UUID.randomUUID(),
            username,
            username + "@example.test",
            username,
            "not-a-real-password",
            UserRole.TECHNICIAN,
            true
        );
        technician.addTeam(team);
        return userRepository.save(technician);
    }
}
