package com.itsm.security;

import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.repository.IncidentUserRepository;
import com.itsm.security.dto.LoginRequest;
import com.itsm.security.dto.LoginResponse;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final IncidentUserRepository userRepository;
    private final JwtService jwtService;

    public AuthService(
        AuthenticationManager authenticationManager,
        IncidentUserRepository userRepository,
        JwtService jwtService
    ) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
            UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password())
        );
        String username = authentication.getName();
        IncidentUser user = userRepository.findByUsername(username)
            .filter(IncidentUser::isActive)
            .orElseThrow(() -> new org.springframework.security.authentication.BadCredentialsException(
                "Invalid username or password"
            ));
        String token = jwtService.issueToken(username);
        return new LoginResponse(
            token,
            "Bearer",
            jwtService.expirationSeconds(),
            user.getId(),
            user.getUsername(),
            user.getRole()
        );
    }
}
