package com.itsm.incident.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

class IncidentRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rejectsMissingRequiredIncidentFields() {
        CreateIncidentRequest request = new CreateIncidentRequest(" ", "Description", null);

        assertThat(validator.validate(request)).hasSize(2);
    }

    @Test
    void rejectsEmptyOrBlankIncidentUpdates() {
        assertThat(validator.validate(new UpdateIncidentRequest(null, null))).isNotEmpty();
        assertThat(validator.validate(new UpdateIncidentRequest(" ", null))).isNotEmpty();
    }

    @Test
    void appliesSafeDefaultPaginationAndAllowsOnlyPageSizesUpToOneHundred() {
        IncidentSearchRequest defaults = searchRequest(null, null, null, null);
        IncidentSearchRequest tooLarge = searchRequest(0, 101, null, null);

        assertThat(defaults.page()).isZero();
        assertThat(defaults.size()).isEqualTo(20);
        assertThat(validator.validate(defaults)).isEmpty();
        assertThat(validator.validate(tooLarge)).isNotEmpty();
    }

    @Test
    void rejectsInconsistentCreationDateRange() {
        IncidentSearchRequest request = searchRequest(
            0,
            20,
            Instant.parse("2026-10-15T00:00:00Z"),
            Instant.parse("2026-10-14T00:00:00Z")
        );

        assertThat(validator.validate(request))
            .extracting(violation -> violation.getPropertyPath().toString())
            .contains("dateRangeValid");
    }

    private IncidentSearchRequest searchRequest(
        Integer page,
        Integer size,
        Instant createdFrom,
        Instant createdTo
    ) {
        return new IncidentSearchRequest(
            null,
            null,
            UUID.randomUUID(),
            null,
            createdFrom,
            createdTo,
            page,
            size,
            null,
            null
        );
    }
}
