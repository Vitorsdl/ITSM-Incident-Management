package com.itsm.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiContractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void documentsAuthenticationIncidentsBearerSecurityAndApiErrors() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.info.title").value("ITSM Incident Management API"))
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
            .andExpect(jsonPath("$.components.schemas.ApiError.required").isArray())
            .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.summary").value(
                "Authenticate and obtain a JWT access token"
            ))
            .andExpect(jsonPath("$.paths['/api/v1/incidents'].get.security[0].bearerAuth").exists())
            .andExpect(jsonPath("$.paths['/api/v1/admin/users'].post.security[0].bearerAuth").exists())
            .andExpect(jsonPath("$.paths['/api/v1/admin/users'].post.responses['403']").exists())
            .andExpect(jsonPath("$.paths['/api/v1/admin/users'].post.responses['500']").exists())
            .andExpect(jsonPath("$.paths['/api/v1/categories'].get.security[0].bearerAuth").exists())
            .andExpect(jsonPath(
                "$.paths['/api/v1/incidents'].get.responses['400'].content['application/json'].schema.$ref"
            ).value("#/components/schemas/ApiError"));
    }
}
