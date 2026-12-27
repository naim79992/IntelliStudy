package com.example.naim.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class QdrantVectorStore implements VectorStorePort {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String collection;
    private volatile boolean collectionEnsured = false;

    public QdrantVectorStore(
            @Value("${app.qdrant.url:http://localhost:6333}") String qdrantUrl,
            @Value("${app.qdrant.collection:intellistudy_chunks}") String collection,
            ObjectMapper objectMapper) {
        this.restClient = RestClient.builder().baseUrl(qdrantUrl).build();
        this.collection = collection;
        this.objectMapper = objectMapper;
    }

    @Override
    public void upsertChunks(List<VectorChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) return;
        float[] sample = chunks.get(0).vector();
        if (sample == null || sample.length == 0) return;

        ensureCollection(sample.length);

        List<Map<String, Object>> points = chunks.stream()
            .filter(c -> c.vector() != null && c.vector().length > 0)
            .map(c -> Map.<String, Object>of(
                "id", c.chunkId(),
                "vector", toFloatList(c.vector()),
                "payload", Map.of(
                    "workspace_id", c.workspaceId(),
                    "document_id", c.documentId(),
                    "file_name", c.fileName(),
                    "page_number", c.pageNumber(),
                    "content", c.content()
                )
            ))
            .toList();

        if (points.isEmpty()) return;

        try {
            restClient.put()
                .uri("/collections/{col}/points?wait=true", collection)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("points", points))
                .retrieve()
                .toBodilessEntity();
        } catch (Exception e) {
            log.warn("Qdrant upsert failed (collection={}): {}", collection, e.getMessage());
        }
    }

    @Override
    public List<ScoredChunk> search(long workspaceId, float[] queryVector, int topK) {
        if (queryVector == null || queryVector.length == 0) return List.of();
        try {
            Map<String, Object> body = Map.of(
                "vector", toFloatList(queryVector),
                "limit", topK,
                "with_payload", true,
                "filter", Map.of(
                    "must", List.of(Map.of(
                        "key", "workspace_id",
                        "match", Map.of("value", workspaceId)
                    ))
                )
            );

            String raw = restClient.post()
                .uri("/collections/{col}/points/search", collection)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

            JsonNode results = objectMapper.readTree(raw).path("result");
            List<ScoredChunk> out = new ArrayList<>();
            if (results.isArray()) {
                for (JsonNode hit : results) {
                    JsonNode payload = hit.path("payload");
                    out.add(new ScoredChunk(
                        hit.path("id").asLong(),
                        payload.path("document_id").asLong(),
                        payload.path("file_name").asText("Document"),
                        payload.path("page_number").asInt(1),
                        payload.path("content").asText(""),
                        hit.path("score").asDouble(0.0)
                    ));
                }
            }
            return out;
        } catch (Exception e) {
            log.warn("Qdrant search unavailable, falling back to MySQL FullText: {}", e.getMessage());
            return List.of();
        }
    }

    @Override
    public void deleteByDocumentId(long documentId) {
        try {
            Map<String, Object> body = Map.of(
                "filter", Map.of(
                    "must", List.of(Map.of(
                        "key", "document_id",
                        "match", Map.of("value", documentId)
                    ))
                )
            );
            restClient.post()
                .uri("/collections/{col}/points/delete?wait=true", collection)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
        } catch (Exception e) {
            log.warn("Qdrant delete failed for documentId={}: {}", documentId, e.getMessage());
        }
    }

    private void ensureCollection(int vectorSize) {
        if (collectionEnsured) return;
        try {
            restClient.get()
                .uri("/collections/{col}", collection)
                .retrieve()
                .toBodilessEntity();
            collectionEnsured = true;
        } catch (Exception ignored) {
            try {
                restClient.put()
                    .uri("/collections/{col}", collection)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                        "vectors", Map.of("size", vectorSize, "distance", "Cosine")
                    ))
                    .retrieve()
                    .toBodilessEntity();
                collectionEnsured = true;
            } catch (Exception e) {
                log.warn("Could not create Qdrant collection {}: {}", collection, e.getMessage());
            }
        }
    }

    private List<Float> toFloatList(float[] arr) {
        List<Float> list = new ArrayList<>(arr.length);
        for (float v : arr) list.add(v);
        return list;
    }
}
