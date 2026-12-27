package com.example.naim.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AskRequest(
    @NotBlank(message = "Question cannot be empty")
    @Size(max = 4000, message = "Question too long")
    String question
) {}
