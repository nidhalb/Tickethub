package com.tickethub.dto;

import java.time.Instant;

import com.tickethub.entity.TicketPriority;
import com.tickethub.entity.TicketStatus;

public record TicketDto(
        Long id,
        String title,
        String description,
        TicketStatus status,
        TicketPriority priority,
        TeamSummaryDto team,
        UserSummaryDto creator,
        UserSummaryDto assignee,
        Instant createdAt,
        Instant updatedAt) {
}
