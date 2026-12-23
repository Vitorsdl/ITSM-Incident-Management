package com.itsm.incident.persistence.repository;

import com.itsm.incident.persistence.entity.IncidentCategory;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface IncidentCategoryRepository extends JpaRepository<IncidentCategory, UUID> {

    boolean existsByName(String name);

    List<IncidentCategory> findAllByOrderByNameAsc();

    List<IncidentCategory> findAllByActiveTrueOrderByNameAsc();
}
