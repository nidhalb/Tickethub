package com.tickethub.dto;

import com.tickethub.entity.AppRole;
import com.tickethub.entity.BusinessRole;

public record UserDetailDto(
        Long id,
        String name,
        String email,
        TeamSummaryDto team,
        AppRole appRole,
        BusinessRole businessRole,
        boolean active,
        boolean canDeleteTickets) {
}
