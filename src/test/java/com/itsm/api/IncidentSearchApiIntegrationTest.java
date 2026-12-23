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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class IncidentSearchApiIntegrationTest {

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
    private IncidentUser otherRequester;
    private IncidentUser manager;
    private IncidentUser technician;
    private Team teamA;
    private Team teamB;
    private IncidentCategory categoryA;
    private IncidentCategory categoryB;

    @BeforeEach
    void createSearchActorsAndCategories() {
        teamA = teamRepository.save(new Team(UUID.randomUUID(), "Search team A", true));
        teamB = teamRepository.save(new Team(UUID.randomUUID(), "Search team B", true));
        requester = saveUser("search-requester", UserRole.USER);
        otherRequester = saveUser("search-other-requester", UserRole.USER);
        manager = saveUser("search-manager", UserRole.MANAGER);
        technician = new IncidentUser(
            UUID.randomUUID(),
            "search-technician",
            "search-technician@example.test",
            "Search Technician",
            "not-a-real-password",
            UserRole.TECHNICIAN,
            true
        );
        technician.addTeam(teamA);
        technician = userRepository.save(technician);
        categoryA = categoryRepository.save(new IncidentCategory(UUID.randomUUID(), "Search category A", true, teamA));
        categoryB = categoryRepository.save(new IncidentCategory(UUID.randomUUID(), "Search category B", true, teamB));
    }

    @Test
    void appliesRoleVisibilityFiltersAndPaginationToPersistedIncidents() throws Exception {
        String requesterToken = jwtService.issueToken(requester.getUsername());
        String otherRequesterToken = jwtService.issueToken(otherRequester.getUsername());
        String managerToken = jwtService.issueToken(manager.getUsername());
        String technicianToken = jwtService.issueToken(technician.getUsername());

        String ownFirstIncident = openIncident(requesterToken, categoryA);
        openIncident(requesterToken, categoryA);
        openIncident(otherRequesterToken, categoryA);
        openIncident(requesterToken, categoryB);

        mockMvc.perform(get("/api/v1/incidents")
                .header("Authorization", "Bearer " + requesterToken)
                .param("status", "OPEN")
                .param("priority", "MEDIUM")
                .param("responsibleTeamId", teamA.getId().toString())
                .param("page", "0")
                .param("size", "1")
                .param("sortBy", "CREATED_AT")
                .param("sortDirection", "ASC"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.content.length()").value(1));

        mockMvc.perform(get("/api/v1/incidents")
                .header("Authorization", "Bearer " + requesterToken)
                .param("responsibleTeamId", teamA.getId().toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.content[?(@.id == '" + ownFirstIncident + "')]").isArray());

        mockMvc.perform(get("/api/v1/incidents")
                .header("Authorization", "Bearer " + technicianToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(3))
            .andExpect(jsonPath("$.content[?(@.responsibleTeamId == '" + teamB.getId() + "')]").isEmpty());

        mockMvc.perform(get("/api/v1/incidents")
                .header("Authorization", "Bearer " + managerToken)
                .param("responsibleTeamId", teamB.getId().toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].responsibleTeamId").value(teamB.getId().toString()));
    }

    private String openIncident(String token, IncidentCategory category) throws Exception {
        String response = mockMvc.perform(post("/api/v1/incidents")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "title", "Search flow incident",
                    "description", "Incident created to verify search visibility and pagination",
                    "categoryId", category.getId()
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
}
