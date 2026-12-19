package com.tickethub.service;

import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.tickethub.dto.CreateUserRequest;
import com.tickethub.dto.TeamSummaryDto;
import com.tickethub.dto.UpdateUserRequest;
import com.tickethub.dto.UserDetailDto;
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

    public UserDetailDto getUser(Long id) {
        User user = findUser(id);
        checkCanSee(user);
        boolean canDeleteTickets = keycloakAdminService.hasDeletePermission(user.getKeycloakId());
        return toDetail(user, canDeleteTickets);
    }

    @Transactional
    public UserDto createUser(CreateUserRequest request) {
        checkCanCreate(request);

        if (userRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with this email already exists");
        }

        Team team = findTeamForRole(request.appRole(), request.teamId(), request.businessRole() != null);

        String keycloakId = keycloakAdminService.createUser(request.username(), request.email(),
                request.firstName(), request.lastName());

        try {
            keycloakAdminService.setAppRole(keycloakId, roleName(request.appRole()));
            if (request.canDeleteTickets()) {
                keycloakAdminService.setDeletePermission(keycloakId, true);
            }

            User user = new User();
            user.setKeycloakId(keycloakId);
            user.setName(fullName(request.firstName(), request.lastName()));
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

    @Transactional
    public UserDetailDto updateUser(Long id, UpdateUserRequest request) {
        User user = findUser(id);
        checkCanManage(user);
        checkUpdateIsAllowed(user, request);

        Team newTeam = findTeamForRole(request.appRole(), request.teamId(), request.businessRole() != null);
        AppRole oldRole = user.getAppRole();
        Team oldTeam = user.getTeam();

        if (oldTeam != null && isTeamAdminOf(user, oldTeam)
                && (request.appRole() != AppRole.TEAM_ADMIN || !oldTeam.equals(newTeam))) {
            oldTeam.setTeamAdmin(null);
        }

        user.setName(fullName(request.firstName(), request.lastName()));
        user.setTeam(newTeam);
        user.setAppRole(request.appRole());
        user.setBusinessRole(request.appRole() == AppRole.SUPER_USER ? null : request.businessRole());
        userRepository.saveAndFlush(user);

        if (newTeam != null && request.appRole() == AppRole.TEAM_ADMIN && newTeam.getTeamAdmin() == null) {
            newTeam.setTeamAdmin(user);
        }

        keycloakAdminService.updateName(user.getKeycloakId(), request.firstName().trim(), request.lastName().trim());
        if (oldRole != request.appRole()) {
            keycloakAdminService.setAppRole(user.getKeycloakId(), roleName(request.appRole()));
        }
        keycloakAdminService.setDeletePermission(user.getKeycloakId(), request.canDeleteTickets());

        return toDetail(user, request.canDeleteTickets() || request.appRole() == AppRole.TEAM_ADMIN);
    }

    @Transactional
    public void deleteUser(Long id) {
        User user = findUser(id);
        checkCanManage(user);

        if (user.getId().equals(currentUserService.getCurrentUser().getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot delete your own account");
        }

        Team team = user.getTeam();
        if (team != null && isTeamAdminOf(user, team)) {
            team.setTeamAdmin(null);
        }

        user.setActive(false);
        user.setDeletedAt(Instant.now());
        userRepository.saveAndFlush(user);

        keycloakAdminService.disableUser(user.getKeycloakId());
    }

    private void checkCanCreate(CreateUserRequest request) {
        if (currentUserService.hasRole(CurrentUserService.SUPER_USER)) {
            if (request.appRole() == AppRole.SUPER_USER && request.teamId() != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A super user has no team");
            }
            return;
        }

        if (currentUserService.hasRole(CurrentUserService.TEAM_ADMIN)) {
            checkTeamAdminRequest(request.teamId(), request.appRole());
            return;
        }

        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can create users");
    }

    private void checkCanSee(User user) {
        if (currentUserService.hasRole(CurrentUserService.SUPER_USER)) {
            return;
        }
        if (currentUserService.hasRole(CurrentUserService.TEAM_ADMIN) && isInMyTeam(user)) {
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot access user " + user.getId());
    }

    private void checkCanManage(User user) {
        if (currentUserService.hasRole(CurrentUserService.SUPER_USER)) {
            return;
        }
        if (currentUserService.hasRole(CurrentUserService.TEAM_ADMIN)
                && isInMyTeam(user) && user.getAppRole() == AppRole.AGENT) {
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only manage agents of your team");
    }

    private void checkUpdateIsAllowed(User user, UpdateUserRequest request) {
        if (currentUserService.hasRole(CurrentUserService.SUPER_USER)) {
            boolean isMe = user.getId().equals(currentUserService.getCurrentUser().getId());
            if (isMe && request.appRole() != user.getAppRole()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot change your own role");
            }
            if (request.appRole() == AppRole.SUPER_USER && request.teamId() != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A super user has no team");
            }
            return;
        }
        checkTeamAdminRequest(request.teamId(), request.appRole());
    }

    private void checkTeamAdminRequest(Long teamId, AppRole appRole) {
        Long myTeamId = currentUserService.getCurrentUser().getTeam().getId();
        if (!myTeamId.equals(teamId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only manage users of your team");
        }
        if (appRole != AppRole.AGENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only manage agents");
        }
    }

    private Team findTeamForRole(AppRole appRole, Long teamId, boolean hasBusinessRole) {
        if (appRole == AppRole.SUPER_USER) {
            return null;
        }
        if (teamId == null || !hasBusinessRole) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Team and business role are required for agents and team admins");
        }
        return teamRepository.findByIdAndDeletedAtIsNull(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));
    }

    private User findUser(Long id) {
        return userRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private boolean isInMyTeam(User user) {
        Team myTeam = currentUserService.getCurrentUser().getTeam();
        return myTeam != null && user.getTeam() != null && myTeam.getId().equals(user.getTeam().getId());
    }

    private boolean isTeamAdminOf(User user, Team team) {
        return team.getTeamAdmin() != null && team.getTeamAdmin().getId().equals(user.getId());
    }

    private String roleName(AppRole appRole) {
        return appRole.name().toLowerCase();
    }

    private String fullName(String firstName, String lastName) {
        return firstName.trim() + " " + lastName.trim();
    }

    private UserDto toDto(User user) {
        return new UserDto(user.getId(), user.getName(), user.getEmail(), toTeamSummary(user.getTeam()),
                user.getAppRole(), user.getBusinessRole(), user.isActive());
    }

    private UserDetailDto toDetail(User user, boolean canDeleteTickets) {
        return new UserDetailDto(user.getId(), user.getName(), user.getEmail(), toTeamSummary(user.getTeam()),
                user.getAppRole(), user.getBusinessRole(), user.isActive(), canDeleteTickets);
    }

    private TeamSummaryDto toTeamSummary(Team team) {
        return team == null ? null : new TeamSummaryDto(team.getId(), team.getName());
    }
}
