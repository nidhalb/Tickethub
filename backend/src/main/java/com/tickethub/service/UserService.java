package com.tickethub.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.tickethub.dto.CreateUserRequest;
import com.tickethub.dto.TeamSummaryDto;
import com.tickethub.dto.UserDto;
import com.tickethub.entity.AppRole;
import com.tickethub.entity.Team;
import com.tickethub.entity.User;
import com.tickethub.repository.TeamRepository;
import com.tickethub.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final CurrentUserService currentUserService;
    private final KeycloakAdminService keycloakAdminService;

    public UserService(UserRepository userRepository, TeamRepository teamRepository,
            CurrentUserService currentUserService, KeycloakAdminService keycloakAdminService) {
        this.userRepository = userRepository;
        this.teamRepository = teamRepository;
        this.currentUserService = currentUserService;
        this.keycloakAdminService = keycloakAdminService;
    }

    public Page<UserDto> getUsers(String search, Long teamId, Pageable pageable) {
        String name = search == null ? "" : search.trim();

        if (currentUserService.hasRole(CurrentUserService.SUPER_USER)) {
            Page<User> users = teamId == null
                    ? userRepository.findByDeletedAtIsNullAndNameContainingIgnoreCase(name, pageable)
                    : userRepository.findByTeamIdAndDeletedAtIsNullAndNameContainingIgnoreCase(teamId, name, pageable);
            return users.map(this::toDto);
        }

        if (currentUserService.hasRole(CurrentUserService.TEAM_ADMIN)) {
            Long myTeamId = currentUserService.getCurrentUser().getTeam().getId();
            return userRepository.findByTeamIdAndDeletedAtIsNullAndNameContainingIgnoreCase(myTeamId, name, pageable)
                    .map(this::toDto);
        }

        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can list users");
    }

    @Transactional
    public UserDto createUser(CreateUserRequest request) {
        checkCanCreate(request);

        if (userRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with this email already exists");
        }

        Team team = null;
        if (request.appRole() != AppRole.SUPER_USER) {
            if (request.teamId() == null || request.businessRole() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Team and business role are required for agents and team admins");
            }
            team = teamRepository.findByIdAndDeletedAtIsNull(request.teamId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));
        }

        String keycloakId = keycloakAdminService.createUser(request.username(), request.email(),
                request.firstName(), request.lastName());

        try {
            keycloakAdminService.setAppRole(keycloakId, request.appRole().name().toLowerCase());
            if (request.canDeleteTickets()) {
                keycloakAdminService.setDeletePermission(keycloakId, true);
            }

            User user = new User();
            user.setKeycloakId(keycloakId);
            user.setName(request.firstName().trim() + " " + request.lastName().trim());
            user.setEmail(request.email().trim());
            user.setTeam(team);
            user.setAppRole(request.appRole());
            user.setBusinessRole(request.appRole() == AppRole.SUPER_USER ? null : request.businessRole());
            userRepository.saveAndFlush(user);

            if (team != null && request.appRole() == AppRole.TEAM_ADMIN && team.getTeamAdmin() == null) {
                team.setTeamAdmin(user);
            }

            keycloakAdminService.sendSetPasswordEmail(keycloakId);
            return toDto(user);
        } catch (RuntimeException e) {
            keycloakAdminService.deleteUser(keycloakId);
            throw e;
        }
    }

    private void checkCanCreate(CreateUserRequest request) {
        if (currentUserService.hasRole(CurrentUserService.SUPER_USER)) {
            if (request.appRole() == AppRole.SUPER_USER && request.teamId() != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A super user has no team");
            }
            return;
        }

        if (currentUserService.hasRole(CurrentUserService.TEAM_ADMIN)) {
            Long myTeamId = currentUserService.getCurrentUser().getTeam().getId();
            if (!myTeamId.equals(request.teamId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only create users in your team");
            }
            if (request.appRole() != AppRole.AGENT) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only create agents");
            }
            return;
        }

        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can create users");
    }

    private UserDto toDto(User user) {
        TeamSummaryDto team = user.getTeam() == null
                ? null
                : new TeamSummaryDto(user.getTeam().getId(), user.getTeam().getName());
        return new UserDto(user.getId(), user.getName(), user.getEmail(), team,
                user.getAppRole(), user.getBusinessRole(), user.isActive());
    }
}
