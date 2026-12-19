package com.tickethub.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.tickethub.entity.TicketStatus;

public record TeamDetailDto(
        Long id,
        String name,
        String description,
        UserSummaryDto teamAdmin,
        Instant createdAt,
        List<TeamMemberDto> members,
        Map<TicketStatus, Long> ticketsByStatus,
        List<AgentTicketCountDto> ticketsByAgent) {
}
