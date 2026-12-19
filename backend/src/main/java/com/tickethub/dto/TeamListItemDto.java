package com.tickethub.dto;

import java.time.Instant;

public record TeamListItemDto(
        Long id,
        String name,
        String description,
        UserSummaryDto teamAdmin,
        long memberCount,
        long openTicketCount,
        Instant createdAt) {
}
