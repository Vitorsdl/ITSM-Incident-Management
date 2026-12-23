package com.itsm.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.itsm.incident.application.IncidentApplicationService;
import com.itsm.incident.domain.ActorContext;
import com.itsm.incident.dto.IncidentSearchRequest;
import com.itsm.incident.domain.UserRole;
import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.repository.IncidentUserRepository;
import com.itsm.security.JwtService;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.test.mock.mockito.SpyBean;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiErrorContractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IncidentUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @SpyBean
    private IncidentApplicationService incidentService;

    private String accessToken;

    @BeforeEach
    void createAuthenticatedUser() {
        String unique = UUID.randomUUID().toString();
        IncidentUser user = userRepository.save(new IncidentUser(
            UUID.randomUUID(),
            "error-contract-user-" + unique,
            "error-contract-user-" + unique + "@example.test",
            "Error Contract User",
            passwordEncoder.encode("test-password"),
            UserRole.USER,
            true
        ));
        accessToken = jwtService.issueToken(user.getUsername());
    }

    @Test
    void missingAuthenticationUsesTheStandardApiErrorShape() throws Exception {
        mockMvc.perform(get("/api/v1/incidents"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.timestamp").exists())
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.error").value("Unauthorized"))
            .andExpect(jsonPath("$.message").value("Authentication is required"))
            .andExpect(jsonPath("$.path").value("/api/v1/incidents"));
    }

    @Test
    void malformedJsonUsesTheStandardApiErrorShape() throws Exception {
        mockMvc.perform(post("/api/v1/incidents")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{not-json"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.timestamp").exists())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.error").value("Bad Request"))
            .andExpect(jsonPath("$.message").value("Malformed or invalid request body"))
            .andExpect(jsonPath("$.path").value("/api/v1/incidents"));
    }

    @Test
    void beanValidationErrorsUseTheStandardApiErrorShape() throws Exception {
        mockMvc.perform(post("/api/v1/incidents")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"\",\"description\":\"\",\"categoryId\":null}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").isNotEmpty())
            .andExpect(jsonPath("$.path").value("/api/v1/incidents"));
    }

    @Test
    void invalidPathVariableIsReportedAsAClientError() throws Exception {
        mockMvc.perform(get("/api/v1/incidents/not-a-uuid")
                .header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").value("Invalid value for parameter: incidentId"))
            .andExpect(jsonPath("$.path").value("/api/v1/incidents/not-a-uuid"));
    }

    @Test
    void unsupportedMethodAndMediaTypeUseStandardErrors() throws Exception {
        mockMvc.perform(request(HttpMethod.PATCH, "/api/v1/incidents")
                .header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(jsonPath("$.status").value(405))
            .andExpect(jsonPath("$.path").value("/api/v1/incidents"));

        mockMvc.perform(post("/api/v1/incidents")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.TEXT_PLAIN)
                .content("invalid content type"))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(jsonPath("$.status").value(415))
            .andExpect(jsonPath("$.message").value("Unsupported request content type"))
            .andExpect(jsonPath("$.path").value("/api/v1/incidents"));
    }

    @Test
    void unknownApiResourceUsesStandardNotFoundError() throws Exception {
        mockMvc.perform(get("/api/v1/does-not-exist")
                .header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.message").value("Resource not found"))
            .andExpect(jsonPath("$.path").value("/api/v1/does-not-exist"));
    }

    @Test
    void unexpectedFailuresReturnSanitizedInternalServerErrors() throws Exception {
        String internalDetails = "sensitive database connection details";
        doThrow(new IllegalStateException(internalDetails))
            .when(incidentService)
            .searchIncidents(any(IncidentSearchRequest.class), any(ActorContext.class));

        mockMvc.perform(get("/api/v1/incidents")
                .header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.status").value(500))
            .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
            .andExpect(content().string(not(containsString(internalDetails))))
            .andExpect(content().string(not(containsString("IllegalStateException"))));
    }
}
