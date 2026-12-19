package com.tickethub.dto;

import com.tickethub.entity.AppRole;
import com.tickethub.entity.BusinessRole;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateUserRequest(
        @NotBlank @Size(max = 70) String firstName,
        @NotBlank @Size(max = 70) String lastName,
        Long teamId,
        @NotNull AppRole appRole,
        BusinessRole businessRole,
        boolean canDeleteTickets) {
}
