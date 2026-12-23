package com.itsm.incident.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.AssertTrue;

public record UpdateIncidentRequest(
    @Size(max = 200) String title,
    @Size(max = 10_000) String description
) {
    @AssertTrue(message = "At least one update field must be provided")
    public boolean isUpdatePresent() {
        return title != null || description != null;
    }

    @AssertTrue(message = "Title and description cannot be blank when provided")
    public boolean isProvidedFieldsNotBlank() {
        return (title == null || !title.isBlank()) && (description == null || !description.isBlank());
    }
}
