package com.tickethub.dto;

import com.tickethub.entity.AppRole;
import com.tickethub.entity.BusinessRole;

public record TeamMemberDto(
        Long id,
        String name,
        String email,
        AppRole appRole,
        BusinessRole businessRole,
        boolean active) {
}
