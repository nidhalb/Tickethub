package com.tickethub.dto;

public record AgentStatsDto(Long agentId, String agentName, String teamName,
        long open, long inProgress, long done) {
}
