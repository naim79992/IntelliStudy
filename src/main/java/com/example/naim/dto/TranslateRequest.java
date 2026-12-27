package com.example.naim.dto;

import jakarta.validation.constraints.Size;

public record TranslateRequest(
    @Size(max = 30000, message = "Text exceeds 30,000 character limit")
    String text
) {}
