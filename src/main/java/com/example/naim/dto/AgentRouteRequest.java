package com.example.naim.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AgentRouteRequest(
    @NotBlank(message = "Intent cannot be empty")
    @Size(max = 2000, message = "Intent too long")
    String intent
) {}
