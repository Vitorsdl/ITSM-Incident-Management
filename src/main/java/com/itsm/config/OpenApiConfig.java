package com.itsm.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI itsmOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("ITSM Incident Management API")
                .version("v1")
                .description("""
                    REST API for IT incident management.

                    Authenticate with POST /api/v1/auth/login, then provide the returned
                    access token as an HTTP Bearer token for incident operations.
                    Incident visibility and permissions are enforced by the authenticated
                    user's role and team memberships.
                    """))
            .components(new Components().addSecuritySchemes(
                "bearerAuth",
                new SecurityScheme()
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("JWT")
            ));
    }

    @Bean
    public OpenApiCustomizer apiErrorResponses() {
        return openApi -> {
            openApi.getComponents().addSchemas("ApiError", apiErrorSchema());
            openApi.getPaths().forEach((path, pathItem) ->
                pathItem.readOperationsMap().forEach((method, operation) ->
                    addCommonErrorResponses(path, method, operation)
                )
            );
        };
    }

    private Schema<Object> apiErrorSchema() {
        Schema<Object> schema = new Schema<>();
        schema.setType("object");
        schema.addProperty("timestamp", new StringSchema().format("date-time"));
        schema.addProperty("status", new IntegerSchema().format("int32"));
        schema.addProperty("error", new StringSchema());
        schema.addProperty("message", new StringSchema());
        schema.addProperty("path", new StringSchema());
        schema.setRequired(List.of("timestamp", "status", "error", "message", "path"));
        return schema;
    }

    private void addCommonErrorResponses(String path, PathItem.HttpMethod method, Operation operation) {
        ApiResponses responses = operation.getResponses();
        addErrorResponse(responses, "400", "Invalid request or validation failure");
        addErrorResponse(responses, "401", "Authentication is required or credentials are invalid");
        addErrorResponse(responses, "500", "An unexpected server error occurred");
        if (path.startsWith("/api/v1/incidents")) {
            addErrorResponse(responses, "403", "The authenticated user is not allowed to perform this operation");
            if (path.contains("{incidentId}")) {
                addErrorResponse(responses, "404", "The requested incident was not found");
            }
            if (method != PathItem.HttpMethod.GET && path.contains("{incidentId}")) {
                addErrorResponse(responses, "409", "The requested state transition or concurrent update conflicts");
            }
        }
        if (path.startsWith("/api/v1/admin")) {
            addErrorResponse(responses, "403", "The authenticated user is not an administrator");
            if (method == PathItem.HttpMethod.POST) {
                addErrorResponse(responses, "409", "A resource with the same unique value already exists");
                if (path.endsWith("/categories")) {
                    addErrorResponse(responses, "404", "The responsible team was not found");
                }
            }
        }
        if (operation.getRequestBody() != null) {
            addErrorResponse(responses, "415", "The request content type is not supported");
        }
    }

    private void addErrorResponse(ApiResponses responses, String status, String description) {
        ApiResponse response = new ApiResponse()
            .description(description)
            .content(new Content().addMediaType(
                "application/json",
                new MediaType().schema(new Schema<>().$ref("#/components/schemas/ApiError"))
            ));
        responses.addApiResponse(status, response);
    }
}
