package com.itsm.incident.persistence.repository;

import com.itsm.incident.domain.UserRole;
import com.itsm.incident.dto.IncidentSearchRequest;
import com.itsm.incident.persistence.entity.Incident;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.jpa.domain.Specification;

public final class IncidentSpecifications {

    private IncidentSpecifications() {
    }

    public static Specification<Incident> search(
        IncidentSearchRequest filters,
        UUID authenticatedUserId,
        UserRole role,
        List<UUID> teamIds
    ) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            switch (role) {
                case USER -> predicates.add(criteriaBuilder.equal(
                    root.get("requester").get("id"),
                    authenticatedUserId
                ));
                case TECHNICIAN -> {
                    if (teamIds.isEmpty()) {
                        predicates.add(criteriaBuilder.disjunction());
                    } else {
                        predicates.add(root.get("responsibleTeam").get("id").in(teamIds));
                    }
                }
                case MANAGER, ADMIN -> {
                }
            }

            if (filters.status() != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), filters.status()));
            }
            if (filters.priority() != null) {
                predicates.add(criteriaBuilder.equal(root.get("priority"), filters.priority()));
            }
            if (filters.responsibleTeamId() != null) {
                predicates.add(criteriaBuilder.equal(root.get("responsibleTeam").get("id"), filters.responsibleTeamId()));
            }
            if (filters.assignedTechnicianId() != null) {
                predicates.add(criteriaBuilder.equal(root.get("assignedTechnician").get("id"), filters.assignedTechnicianId()));
            }
            if (filters.createdFrom() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("createdAt"), filters.createdFrom()));
            }
            if (filters.createdTo() != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("createdAt"), filters.createdTo()));
            }

            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
