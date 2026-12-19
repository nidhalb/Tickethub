package com.tickethub.dto;

import com.tickethub.entity.TicketStatus;

import jakarta.validation.constraints.NotNull;

public record StatusRequest(@NotNull TicketStatus status) {
}
