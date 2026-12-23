package com.itsm.admin.dto;

import java.util.UUID;

public record TeamResponse(UUID id, String name, boolean active) {
}
