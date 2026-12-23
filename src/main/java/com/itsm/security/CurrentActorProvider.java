package com.itsm.security;

import com.itsm.incident.application.IncidentForbiddenException;
import com.itsm.incident.domain.ActorContext;
import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.entity.Team;
import com.itsm.incident.persistence.repository.IncidentUserRepository;

import java.util.Set;
import java.util.UUID;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class CurrentActorProvider {

    private final IncidentUserRepository userRepository;

    public CurrentActorProvider(IncidentUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public ActorContext currentActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
            || !(authentication.getPrincipal() instanceof org.springframework.security.core.userdetails.UserDetails principal)) {
            throw new IncidentForbiddenException("An authenticated actor is required");
        }
        IncidentUser user = userRepository.findWithTeamsByUsername(principal.getUsername())
            .filter(IncidentUser::isActive)
            .orElseThrow(() -> new IncidentForbiddenException("The authenticated user is inactive or unavailable"));
        Set<UUID> teamIds = user.getTeams().stream().map(Team::getId).collect(java.util.stream.Collectors.toUnmodifiableSet());
        return new ActorContext(user.getId(), user.getRole(), teamIds);
    }
}
