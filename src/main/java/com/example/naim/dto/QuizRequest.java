package com.example.naim.dto;

import jakarta.validation.constraints.Size;

public record QuizRequest(
    @Size(max = 300, message = "Topic too long")
    String topic,

    @Size(max = 50000, message = "Text exceeds 50,000 character limit")
    String text
) {}
