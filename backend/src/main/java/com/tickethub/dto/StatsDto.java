package com.tickethub.dto;

import java.util.List;
import java.util.Map;

import com.tickethub.entity.TicketStatus;

public record StatsDto(
        long total,
        Map<TicketStatus, Long> byStatus,
        List<TeamStatsDto> byTeam,
        List<AgentStatsDto> agents) {
}
