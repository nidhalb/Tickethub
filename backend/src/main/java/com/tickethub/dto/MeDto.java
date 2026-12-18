package com.tickethub.dto;

import java.util.List;

import com.tickethub.entity.BusinessRole;

public record MeDto(
        Long id,
        String username,
        String name,
        String email,
        List<String> roles,
        List<String> permissions,
        BusinessRole businessRole,
        TeamSummaryDto team,
        List<String> menus) {
}
