package com.tickethub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SuggestRequest(
        @NotBlank @Size(max = 120) String title,
        String description) {
}
