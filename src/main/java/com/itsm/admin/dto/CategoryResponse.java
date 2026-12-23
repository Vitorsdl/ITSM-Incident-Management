package com.itsm.admin.dto;

import java.util.UUID;

public record CategoryResponse(
    UUID id,
    String name,
    boolean active,
    UUID teamId,
    String teamName
) {
}
