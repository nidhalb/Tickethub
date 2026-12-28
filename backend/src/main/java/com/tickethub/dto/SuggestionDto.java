package com.tickethub.dto;

import java.util.List;

import com.tickethub.entity.TicketPriority;

public record SuggestionDto(
        TicketPriority priority,
        Double confidence,
        List<String> topWords,
        String modelVersion,
        String message) {

    public static SuggestionDto unavailable() {
        return new SuggestionDto(null, null, List.of(), null, "suggestion indisponible");
    }
}
