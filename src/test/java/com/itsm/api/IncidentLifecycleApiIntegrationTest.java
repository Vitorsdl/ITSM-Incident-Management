package com.itsm.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.itsm.incident.domain.UserRole;
import com.itsm.incident.persistence.entity.IncidentCategory;
import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.entity.Team;
import com.itsm.incident.persistence.repository.IncidentCategoryRepository;
import com.itsm.incident.persistence.repository.IncidentUserRepository;
import com.itsm.incident.persistence.repository.TeamRepository;
import com.itsm.security.JwtService;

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
class IncidentLifecycleApiIntegrationTest {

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

    private IncidentUser requester;
    private IncidentUser technician;
    private Team team;
    private IncidentCategory category;

    @BeforeEach
    void createLifecycleActorsAndCategory() {
        team = teamRepository.save(new Team(UUID.randomUUID(), "Lifecycle support", true));
        requester = userRepository.save(new IncidentUser(
            UUID.randomUUID(),
            "lifecycle-requester",
            "lifecycle-requester@example.test",
            "Lifecycle Requester",
            passwordEncoder.encode("test-password"),
            UserRole.USER,
            true
        ));
        technician = new IncidentUser(
            UUID.randomUUID(),
            "lifecycle-technician",
            "lifecycle-technician@example.test",
            "Lifecycle Technician",
            passwordEncoder.encode("test-password"),
            UserRole.TECHNICIAN,
            true
        );
        technician.addTeam(team);
        technician = userRepository.save(technician);
        category = categoryRepository.save(
            new IncidentCategory(UUID.randomUUID(), "Lifecycle category", true, team)
        );
    }

    @Test
    void authenticatesCreatesTransitionsAndReadsIncidentAndHistory() throws Exception {
        String loginResponse = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "username", requester.getUsername(),
                    "password", "test-password"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andReturn()
            .getResponse()
            .getContentAsString();
        String requesterToken = objectMapper.readTree(loginResponse).get("accessToken").asText();
        String technicianToken = jwtService.issueToken(technician.getUsername());

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "username", requester.getUsername(),
                    "password", "incorrect-password"
                ))))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/incidents"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/incidents")
                .header("Authorization", "Bearer " + requesterToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"\",\"description\":\"\",\"categoryId\":null}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));

        String openedResponse = mockMvc.perform(post("/api/v1/incidents")
                .header("Authorization", "Bearer " + requesterToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "title", "Cannot sign in",
                    "description", "The employee cannot sign in to the workstation",
                    "categoryId", category.getId()
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.requesterId").value(requester.getId().toString()))
            .andExpect(jsonPath("$.status").value("OPEN"))
            .andExpect(jsonPath("$.priority").value("MEDIUM"))
            .andExpect(jsonPath("$.responsibleTeamId").value(team.getId().toString()))
            .andReturn()
            .getResponse()
            .getContentAsString();
        String incidentId = objectMapper.readTree(openedResponse).get("id").asText();

        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/transitions")
                .header("Authorization", "Bearer " + technicianToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("targetStatus", "RESOLVED", "solution", "Done"))))
            .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/transitions")
                .header("Authorization", "Bearer " + technicianToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("targetStatus", "IN_TRIAGE"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("IN_TRIAGE"));

        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/transitions")
                .header("Authorization", "Bearer " + technicianToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("targetStatus", "IN_PROGRESS"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/transitions")
                .header("Authorization", "Bearer " + technicianToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("targetStatus", "RESOLVED"))))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/transitions")
                .header("Authorization", "Bearer " + technicianToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "targetStatus", "RESOLVED",
                    "solution", "Reinstalled the workstation driver"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RESOLVED"));

        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/transitions")
                .header("Authorization", "Bearer " + technicianToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("targetStatus", "IN_PROGRESS"))))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/transitions")
                .header("Authorization", "Bearer " + technicianToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "targetStatus", "IN_PROGRESS",
                    "justification", "The sign-in problem returned"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(get("/api/v1/incidents/" + incidentId)
                .header("Authorization", "Bearer " + requesterToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(incidentId))
            .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(get("/api/v1/incidents/" + incidentId + "/history")
                .header("Authorization", "Bearer " + requesterToken)
                .param("page", "0")
                .param("size", "20"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(5))
            .andExpect(jsonPath("$.content[0].type").value("INCIDENT_REOPENED"))
            .andExpect(jsonPath("$.content[0].justification").value("The sign-in problem returned"));
    }
}
