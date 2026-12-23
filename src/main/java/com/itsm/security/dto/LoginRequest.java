package com.itsm.security.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginRequest(
    @Schema(description = "Provisioned account username", example = "jane.doe")
    @NotBlank @Size(max = 80) String username,
    @Schema(description = "Account password", format = "password", example = "your-password")
    @NotBlank @Size(max = 200) String password
) {
}
