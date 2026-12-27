package com.example.naim.ai;

public interface LlmGateway {
    String generateText(String prompt);
    float[] embed(String text);
}
