package com.tickethub.dto;

import com.tickethub.entity.TicketPriority;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateTicketRequest(
        @NotBlank @Size(max = 120) String title,
        @NotBlank String description,
        @NotNull TicketPriority priority) {
}
