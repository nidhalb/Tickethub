package com.tickethub.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tickethub.dto.AgentStatsDto;
import com.tickethub.dto.StatsDto;
import com.tickethub.dto.TeamStatsDto;
import com.tickethub.entity.AppRole;
import com.tickethub.entity.Team;
import com.tickethub.entity.TicketStatus;
import com.tickethub.entity.User;
import com.tickethub.repository.TeamRepository;
import com.tickethub.repository.TicketRepository;
import com.tickethub.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class StatsService {

    private final TicketRepository ticketRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;

    public StatsService(TicketRepository ticketRepository, TeamRepository teamRepository,
            UserRepository userRepository) {
        this.ticketRepository = ticketRepository;
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
    }

    public StatsDto getStats() {
        long total = ticketRepository.countByDeletedAtIsNull();

        Map<TicketStatus, Long> byStatus = new LinkedHashMap<>();
        for (TicketStatus status : TicketStatus.values()) {
            byStatus.put(status, ticketRepository.countByStatusAndDeletedAtIsNull(status));
        }

        List<TeamStatsDto> byTeam = new ArrayList<>();
        for (Team team : teamRepository.findByDeletedAtIsNullOrderByName()) {
            long count = ticketRepository.countByTeamIdAndDeletedAtIsNull(team.getId());
            byTeam.add(new TeamStatsDto(team.getId(), team.getName(), count));
        }

        List<AgentStatsDto> agents = new ArrayList<>();
        for (User agent : userRepository.findByAppRoleAndActiveTrueAndDeletedAtIsNullOrderByName(AppRole.AGENT)) {
            agents.add(new AgentStatsDto(agent.getId(), agent.getName(), agent.getTeam().getName(),
                    countFor(agent, TicketStatus.OPEN),
                    countFor(agent, TicketStatus.IN_PROGRESS),
                    countFor(agent, TicketStatus.DONE)));
        }

        return new StatsDto(total, byStatus, byTeam, agents);
    }

    private long countFor(User agent, TicketStatus status) {
        return ticketRepository.countByAssigneeIdAndStatusAndDeletedAtIsNull(agent.getId(), status);
    }
}
