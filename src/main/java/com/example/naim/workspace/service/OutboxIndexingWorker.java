package com.example.naim.workspace.service;

import com.example.naim.ai.LlmGateway;
import com.example.naim.cef.model.Edge;
import com.example.naim.cef.model.Node;
import com.example.naim.cef.store.GraphStore;
import com.example.naim.cef.store.duckdb.InMemoryGraph;
import com.example.naim.common.JsonCleaner;
import com.example.naim.rag.VectorStorePort;
import com.example.naim.workspace.model.DocumentChunk;
import com.example.naim.workspace.model.OutboxEvent;
import com.example.naim.workspace.model.StudyDocument;
import com.example.naim.workspace.repository.DocumentChunkRepository;
import com.example.naim.workspace.repository.OutboxEventRepository;
import com.example.naim.workspace.repository.StudyDocumentRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxIndexingWorker {

    private static final int MAX_RETRIES = 3;
    private static final int GRAPH_BATCH_SIZE = 5;

    private final OutboxEventRepository outboxRepo;
    private final StudyDocumentRepository documentRepo;
    private final DocumentChunkRepository chunkRepo;
    private final VectorStorePort vectorStore;
    private final LlmGateway llmGateway;
    private final GraphStore graphStore;
    private final InMemoryGraph inMemoryGraph;
    private final ObjectMapper objectMapper;

    @Scheduled(fixedDelay = 3000)
    public void processPendingEvents() {
        List<OutboxEvent> pending = outboxRepo.findByStatusOrderByCreatedAtAsc(
            OutboxEvent.Status.PENDING, PageRequest.of(0, 5)
        );
        for (OutboxEvent event : pending) {
            processSingleEvent(event);
        }
    }

    @Transactional
    protected void processSingleEvent(OutboxEvent event) {
        event.setStatus(OutboxEvent.Status.PROCESSING);
        outboxRepo.save(event);

        try {
            if (OutboxEvent.EventType.INDEX_DOCUMENT == event.getEventType()) {
                indexDocument(event.getAggregateId());
            }
            event.setStatus(OutboxEvent.Status.COMPLETED);
            event.setLastError(null);
        } catch (Exception e) {
            log.error("Outbox event {} failed: {}", event.getId(), e.getMessage());
            int retries = event.getRetryCount() + 1;
            event.setRetryCount(retries);
            event.setLastError(truncate(e.getMessage(), 500));
            event.setStatus(retries >= MAX_RETRIES ? OutboxEvent.Status.FAILED : OutboxEvent.Status.PENDING);
        }
        outboxRepo.save(event);
    }

    private void indexDocument(Long documentId) {
        StudyDocument doc = documentRepo.findById(documentId)
            .orElseThrow(() -> new IllegalStateException("Document not found: " + documentId));

        doc.setIndexingStatus(StudyDocument.IndexingStatus.PROCESSING);
        documentRepo.save(doc);

        try {
            List<DocumentChunk> chunks = chunkRepo.findByDocumentOrderByChunkIndexAsc(doc);
            long workspaceId = doc.getWorkspace().getId();
            String graphKey = "ws_" + workspaceId;

            List<VectorStorePort.VectorChunk> vectorChunks = new ArrayList<>(chunks.size());
            for (DocumentChunk chunk : chunks) {
                float[] embedding = llmGateway.embed(chunk.getContent());
                if (embedding.length > 0) {
                    vectorChunks.add(new VectorStorePort.VectorChunk(
                        chunk.getId(), workspaceId, doc.getId(), doc.getFileName(),
                        chunk.getPageNumber(), chunk.getContent(), embedding
                    ));
                }
            }
            if (!chunks.isEmpty() && vectorChunks.isEmpty()) {
                throw new IllegalStateException("Embedding generation failed for all chunks");
            }
            vectorStore.upsertChunks(vectorChunks);

            extractBatchedGraph(chunks, graphKey);
            inMemoryGraph.refresh(graphKey);

            doc.setIndexingStatus(StudyDocument.IndexingStatus.COMPLETED);
            doc.setErrorMessage(null);
            documentRepo.save(doc);
        } catch (Exception e) {
            doc.setIndexingStatus(StudyDocument.IndexingStatus.FAILED);
            doc.setErrorMessage(truncate(e.getMessage(), 500));
            documentRepo.save(doc);
            throw e;
        }
    }

    private void extractBatchedGraph(List<DocumentChunk> chunks, String graphKey) {
        StringBuilder batch = new StringBuilder();
        int count = 0;
        for (DocumentChunk chunk : chunks) {
            batch.append(chunk.getContent()).append("\n\n");
            count++;
            if (count >= GRAPH_BATCH_SIZE) {
                extractAndSaveGraph(batch.toString(), graphKey);
                batch.setLength(0);
                count = 0;
            }
        }
        if (!batch.isEmpty()) {
            extractAndSaveGraph(batch.toString(), graphKey);
        }
    }

    private void extractAndSaveGraph(String text, String graphKey) {
        try {
            String prompt = """
                Extract a concise knowledge graph from the study text below.
                Return ONLY a JSON object (no markdown):
                {
                  "nodes": [{"label": "Concept Name", "type": "ENTITY|CONCEPT"}],
                  "edges": [{"from": "LabelA", "to": "LabelB", "relation": "relationship"}]
                }
                TEXT:
                %s
                """.formatted(text.substring(0, Math.min(text.length(), 6000)));

            String raw = JsonCleaner.stripMarkdownFences(llmGateway.generateText(prompt));
            JsonNode root = objectMapper.readTree(raw);

            JsonNode nodes = root.path("nodes");
            if (nodes.isArray()) {
                for (JsonNode n : nodes) {
                    String label = n.path("label").asText();
                    String type = n.path("type").asText("CONCEPT");
                    if (!label.isBlank()) {
                        graphStore.saveNode(new Node(graphKey + "_" + label.toLowerCase(), graphKey, label, type, 1));
                    }
                }
            }
            JsonNode edges = root.path("edges");
            if (edges.isArray()) {
                for (JsonNode e : edges) {
                    String from = e.path("from").asText().toLowerCase();
                    String to = e.path("to").asText().toLowerCase();
                    String rel = e.path("relation").asText("RELATED_TO");
                    if (!from.isBlank() && !to.isBlank()) {
                        graphStore.saveEdge(new Edge(graphKey + "_" + from, graphKey + "_" + to, graphKey, rel, 1));
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Batched graph extraction skipped: {}", e.getMessage());
        }
    }

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
