package com.tickethub.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.tickethub.dto.SuggestRequest;
import com.tickethub.dto.SuggestionDto;
import com.tickethub.service.SuggestionService;

import jakarta.validation.Valid;

@RestController
public class SuggestionController {

    private final SuggestionService suggestionService;

    public SuggestionController(SuggestionService suggestionService) {
        this.suggestionService = suggestionService;
    }

    @PostMapping("/api/tickets/suggest")
    @PreAuthorize("hasAnyRole('super_user', 'team_admin', 'agent')")
    public SuggestionDto suggest(@Valid @RequestBody SuggestRequest request) {
        return suggestionService.suggest(request);
    }
}
