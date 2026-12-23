package com.itsm.incident.persistence.repository;

import com.itsm.incident.persistence.entity.IncidentUser;

import java.util.Optional;
import java.util.UUID;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncidentUserRepository extends JpaRepository<IncidentUser, UUID> {

    Optional<IncidentUser> findByUsername(String username);

    @EntityGraph(attributePaths = "teams")
    Optional<IncidentUser> findWithTeamsByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    @EntityGraph(attributePaths = "teams")
    List<IncidentUser> findAllByOrderByUsernameAsc();
}
