package com.tickethub.service;

import java.util.List;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import com.tickethub.entity.User;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.tickethub.repository.UserRepository;

@Service
public class CurrentUserService {

    public static final String SUPER_USER = "super_user";
    public static final String TEAM_ADMIN = "team_admin";
    public static final String AGENT = "agent";
    private static final Set<String> APP_ROLES = Set.of(SUPER_USER, TEAM_ADMIN, AGENT);

    private final UserRepository userRepository;

    public CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User getCurrentUser() {
        String keycloakId = jwt().getSubject();
        return userRepository.findByKeycloakIdAndDeletedAtIsNull(keycloakId)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Account not registered or disabled"));
    }

    public String username() {
        return jwt().getClaimAsString("preferred_username");
    }

    public List<String> roles() {
        return authorityNames().stream()
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .filter(APP_ROLES::contains)
                .sorted()
                .toList();
    }

    public List<String> permissions() {
        return authorityNames().stream()
                .filter(a -> !a.startsWith("ROLE_"))
                .sorted()
                .toList();
    }

    public boolean hasRole(String role) {
        return roles().contains(role);
    }

    public boolean hasPermission(String permission) {
        return permissions().contains(permission);
    }

    private List<String> authorityNames() {
        return authentication().getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
    }

    private Jwt jwt() {
        return (Jwt) authentication().getPrincipal();
    }

    private Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
