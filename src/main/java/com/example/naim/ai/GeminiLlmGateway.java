package com.example.naim.ai;

import com.google.genai.Client;
import com.google.genai.types.ContentEmbedding;
import com.google.genai.types.EmbedContentResponse;
import com.google.genai.types.GenerateContentResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class GeminiLlmGateway implements LlmGateway {

    private final Client client;

    @Value("${app.ai.chat-model:gemini-2.5-flash}")
    private String chatModel;

    @Value("${app.ai.embed-model:gemini-embedding-001}")
    private String embedModel;

    @Override
    public String generateText(String prompt) {
        GenerateContentResponse response = client.models.generateContent(chatModel, prompt, null);
        return response.text() != null ? response.text() : "";
    }

    @Override
    public float[] embed(String text) {
        try {
            EmbedContentResponse response = client.models.embedContent(embedModel, text, null);
            List<Float> values = response.embeddings()
                .filter(list -> !list.isEmpty())
                .map(list -> list.get(0))
                .flatMap(ContentEmbedding::values)
                .orElse(List.of());

            float[] arr = new float[values.size()];
            for (int i = 0; i < values.size(); i++) {
                arr[i] = values.get(i);
            }
            return arr;
        } catch (Exception e) {
            log.error("Embedding generation failed: {}", e.getMessage());
            return new float[0];
        }
    }
}
