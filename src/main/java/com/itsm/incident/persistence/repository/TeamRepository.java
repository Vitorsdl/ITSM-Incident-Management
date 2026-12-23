package com.itsm.incident.persistence.repository;

import com.itsm.incident.persistence.entity.Team;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamRepository extends JpaRepository<Team, UUID> {

    boolean existsByName(String name);

    List<Team> findAllByOrderByNameAsc();
}
