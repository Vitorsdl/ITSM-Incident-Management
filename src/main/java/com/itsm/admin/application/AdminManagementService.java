package com.itsm.admin.application;

import com.itsm.admin.dto.CategoryResponse;
import com.itsm.admin.dto.CreateCategoryRequest;
import com.itsm.admin.dto.CreateTeamRequest;
import com.itsm.admin.dto.CreateUserRequest;
import com.itsm.admin.dto.TeamResponse;
import com.itsm.admin.dto.UserResponse;
import com.itsm.incident.application.IncidentConflictException;
import com.itsm.incident.application.IncidentForbiddenException;
import com.itsm.incident.application.IncidentNotFoundException;
import com.itsm.incident.application.IncidentValidationException;
import com.itsm.incident.domain.UserRole;
import com.itsm.incident.persistence.entity.IncidentCategory;
import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.entity.Team;
import com.itsm.incident.persistence.repository.IncidentCategoryRepository;
import com.itsm.incident.persistence.repository.IncidentUserRepository;
import com.itsm.incident.persistence.repository.TeamRepository;
import com.itsm.security.CurrentActorProvider;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminManagementService {

    private final IncidentUserRepository userRepository;
    private final TeamRepository teamRepository;
    private final IncidentCategoryRepository categoryRepository;
    private final CurrentActorProvider currentActorProvider;
    private final PasswordEncoder passwordEncoder;

    public AdminManagementService(
        IncidentUserRepository userRepository,
        TeamRepository teamRepository,
        IncidentCategoryRepository categoryRepository,
        CurrentActorProvider currentActorProvider,
        PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.teamRepository = teamRepository;
        this.categoryRepository = categoryRepository;
        this.currentActorProvider = currentActorProvider;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listUsers() {
        requireAdministrator();
        return userRepository.findAllByOrderByUsernameAsc().stream().map(this::toUserResponse).toList();
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        requireAdministrator();
        validatePasswordSize(request.password());
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsername(username) || userRepository.existsByEmail(email)) {
            throw new IncidentConflictException("A user with this username or email already exists");
        }

        Set<Team> teams = resolveActiveTeams(request.teamIds());
        if (request.role() == UserRole.TECHNICIAN && teams.isEmpty()) {
            throw new IncidentValidationException("Technicians must belong to at least one active team");
        }
        IncidentUser user = new IncidentUser(
            UUID.randomUUID(),
            username,
            email,
            request.displayName().trim(),
            passwordEncoder.encode(request.password()),
            request.role(),
            true
        );
        teams.forEach(user::addTeam);
        return toUserResponse(userRepository.saveAndFlush(user));
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> listTeams() {
        requireAdministrator();
        return teamRepository.findAllByOrderByNameAsc().stream().map(this::toTeamResponse).toList();
    }

    @Transactional
    public TeamResponse createTeam(CreateTeamRequest request) {
        requireAdministrator();
        String name = request.name().trim();
        if (teamRepository.existsByName(name)) {
            throw new IncidentConflictException("A team with this name already exists");
        }
        return toTeamResponse(teamRepository.saveAndFlush(new Team(UUID.randomUUID(), name, true)));
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories() {
        requireAdministrator();
        return categoryRepository.findAllByOrderByNameAsc().stream().map(this::toCategoryResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listActiveCategories() {
        return categoryRepository.findAllByActiveTrueOrderByNameAsc().stream().map(this::toCategoryResponse).toList();
    }

    @Transactional
    public CategoryResponse createCategory(CreateCategoryRequest request) {
        requireAdministrator();
        String name = request.name().trim();
        if (categoryRepository.existsByName(name)) {
            throw new IncidentConflictException("A category with this name already exists");
        }
        Team team = teamRepository.findById(request.teamId())
            .filter(Team::isActive)
            .orElseThrow(() -> new IncidentNotFoundException("Active team not found"));
        return toCategoryResponse(categoryRepository.saveAndFlush(
            new IncidentCategory(UUID.randomUUID(), name, true, team)
        ));
    }

    private void requireAdministrator() {
        if (currentActorProvider.currentActor().role() != UserRole.ADMIN) {
            throw new IncidentForbiddenException("This operation requires an administrator");
        }
    }

    private Set<Team> resolveActiveTeams(Set<UUID> teamIds) {
        List<Team> teams = teamRepository.findAllById(teamIds);
        if (teams.size() != teamIds.size()) {
            throw new IncidentNotFoundException("One or more teams do not exist");
        }
        if (teams.stream().anyMatch(team -> !team.isActive())) {
            throw new IncidentValidationException("Users can only be assigned to active teams");
        }
        return Set.copyOf(teams);
    }

    private void validatePasswordSize(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IncidentValidationException("Password must not exceed 72 UTF-8 bytes");
        }
    }

    private UserResponse toUserResponse(IncidentUser user) {
        return new UserResponse(
            user.getId(),
            user.getUsername(),
            user.getEmail(),
            user.getDisplayName(),
            user.getRole(),
            user.isActive(),
            user.getTeams().stream().map(Team::getId).collect(Collectors.toUnmodifiableSet())
        );
    }

    private TeamResponse toTeamResponse(Team team) {
        return new TeamResponse(team.getId(), team.getName(), team.isActive());
    }

    private CategoryResponse toCategoryResponse(IncidentCategory category) {
        return new CategoryResponse(
            category.getId(),
            category.getName(),
            category.isActive(),
            category.getTeam().getId(),
            category.getTeam().getName()
        );
    }
}
