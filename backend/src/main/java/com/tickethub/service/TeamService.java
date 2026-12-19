package com.tickethub.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.tickethub.dto.AgentTicketCountDto;
import com.tickethub.dto.TeamDetailDto;
import com.tickethub.dto.TeamListItemDto;
import com.tickethub.dto.TeamMemberDto;
import com.tickethub.dto.UserSummaryDto;
import com.tickethub.entity.AppRole;
import com.tickethub.entity.Team;
import com.tickethub.entity.TicketStatus;
import com.tickethub.entity.User;
import com.tickethub.repository.TeamRepository;
import com.tickethub.repository.TicketRepository;
import com.tickethub.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class TeamService {

    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final TicketRepository ticketRepository;
    private final CurrentUserService currentUserService;

    public TeamService(TeamRepository teamRepository, UserRepository userRepository,
            TicketRepository ticketRepository, CurrentUserService currentUserService) {
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
        this.ticketRepository = ticketRepository;
        this.currentUserService = currentUserService;
    }

    public Page<TeamListItemDto> getTeams(String search, Pageable pageable) {
        String name = search == null ? "" : search.trim();

        if (currentUserService.hasRole(CurrentUserService.SUPER_USER)) {
            return teamRepository.findByDeletedAtIsNullAndNameContainingIgnoreCase(name, pageable)
                    .map(this::toListItem);
        }

        if (currentUserService.hasRole(CurrentUserService.TEAM_ADMIN)) {
            Long myTeamId = currentUserService.getCurrentUser().getTeam().getId();
            return teamRepository.findByIdAndDeletedAtIsNullAndNameContainingIgnoreCase(myTeamId, name, pageable)
                    .map(this::toListItem);
        }

        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can list teams");
    }

    public TeamDetailDto getTeam(Long id) {
        checkCanSeeTeam(id);

        Team team = teamRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));

        List<User> users = userRepository.findByTeamIdAndDeletedAtIsNull(id);

        List<TeamMemberDto> members = new ArrayList<>();
        List<AgentTicketCountDto> ticketsByAgent = new ArrayList<>();
        for (User user : users) {
            members.add(new TeamMemberDto(user.getId(), user.getName(), user.getEmail(),
                    user.getAppRole(), user.getBusinessRole(), user.isActive()));

            if (user.getAppRole() == AppRole.AGENT) {
                long count = ticketRepository.countByTeamIdAndAssigneeIdAndDeletedAtIsNull(id, user.getId());
                ticketsByAgent.add(new AgentTicketCountDto(user.getId(), user.getName(), count));
            }
        }

        Map<TicketStatus, Long> ticketsByStatus = new LinkedHashMap<>();
        for (TicketStatus status : TicketStatus.values()) {
            ticketsByStatus.put(status, ticketRepository.countByTeamIdAndStatusAndDeletedAtIsNull(id, status));
        }

        return new TeamDetailDto(team.getId(), team.getName(), team.getDescription(),
                toSummary(team.getTeamAdmin()), team.getCreatedAt(), members, ticketsByStatus, ticketsByAgent);
    }

    private void checkCanSeeTeam(Long teamId) {
        if (currentUserService.hasRole(CurrentUserService.SUPER_USER)) {
            return;
        }
        if (currentUserService.hasRole(CurrentUserService.TEAM_ADMIN)) {
            Team myTeam = currentUserService.getCurrentUser().getTeam();
            if (myTeam.getId().equals(teamId)) {
                return;
            }
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot access team " + teamId);
    }

    private TeamListItemDto toListItem(Team team) {
        long members = userRepository.countByTeamIdAndActiveTrueAndDeletedAtIsNull(team.getId());
        long openTickets = ticketRepository.countByTeamIdAndStatusAndDeletedAtIsNull(team.getId(), TicketStatus.OPEN);
        return new TeamListItemDto(team.getId(), team.getName(), team.getDescription(),
                toSummary(team.getTeamAdmin()), members, openTickets, team.getCreatedAt());
    }

    private UserSummaryDto toSummary(User user) {
        return user == null ? null : new UserSummaryDto(user.getId(), user.getName());
    }
}
