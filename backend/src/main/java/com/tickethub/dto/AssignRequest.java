package com.tickethub.dto;

import jakarta.validation.constraints.NotNull;

public record AssignRequest(@NotNull Long agentId) {
}
