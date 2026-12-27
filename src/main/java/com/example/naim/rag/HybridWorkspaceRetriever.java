package com.example.naim.rag;

import com.example.naim.ai.LlmGateway;
import com.example.naim.cef.store.duckdb.InMemoryGraph;
import com.example.naim.workspace.model.DocumentChunk;
import com.example.naim.workspace.repository.DocumentChunkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HybridWorkspaceRetriever {

    private static final int RRF_K = 60;

    public record CitationChunk(
        long chunkId,
        long documentId,
        String fileName,
        int pageNumber,
        String content,
        double score
    ) {}

    public record RetrievalResult(
        String formattedContext,
        List<CitationChunk> citations
    ) {}

    private final VectorStorePort vectorStore;
    private final DocumentChunkRepository chunkRepo;
    private final InMemoryGraph inMemoryGraph;
    private final LlmGateway llmGateway;

    @Transactional(readOnly = true)
    public RetrievalResult retrieve(long workspaceId, String query, int topK) {
        float[] queryVec = llmGateway.embed(query);
        List<VectorStorePort.ScoredChunk> vectorHits = vectorStore.search(workspaceId, queryVec, topK * 2);
        List<DocumentChunk> ftsHits = safeFullTextSearch(workspaceId, query, topK * 2);

        Map<Long, CitationChunk> byChunkId = new LinkedHashMap<>();
        Map<Long, Double> rrfScores = new HashMap<>();

        for (int i = 0; i < vectorHits.size(); i++) {
            VectorStorePort.ScoredChunk hit = vectorHits.get(i);
            byChunkId.putIfAbsent(hit.chunkId(), new CitationChunk(
                hit.chunkId(), hit.documentId(), hit.fileName(), hit.pageNumber(), hit.content(), 0.0
            ));
            rrfScores.merge(hit.chunkId(), 1.0 / (RRF_K + i + 1), Double::sum);
        }

        for (int i = 0; i < ftsHits.size(); i++) {
            DocumentChunk dc = ftsHits.get(i);
            byChunkId.putIfAbsent(dc.getId(), new CitationChunk(
                dc.getId(),
                dc.getDocument().getId(),
                dc.getDocument().getFileName(),
                dc.getPageNumber(),
                dc.getContent(),
                0.0
            ));
            rrfScores.merge(dc.getId(), 1.0 / (RRF_K + i + 1), Double::sum);
        }

        if (byChunkId.isEmpty()) {
            List<DocumentChunk> fallback = chunkRepo.findTop6ByDocumentWorkspaceIdOrderByDocumentIdAscChunkIndexAsc(workspaceId);
            for (int i = 0; i < fallback.size(); i++) {
                DocumentChunk dc = fallback.get(i);
                byChunkId.putIfAbsent(dc.getId(), new CitationChunk(
                    dc.getId(),
                    dc.getDocument().getId(),
                    dc.getDocument().getFileName(),
                    dc.getPageNumber(),
                    dc.getContent(),
                    0.0
                ));
                rrfScores.merge(dc.getId(), 1.0 / (RRF_K + i + 1), Double::sum);
            }
        }

        Set<String> queryTerms = Arrays.stream(query.toLowerCase().split("[\\s\\p{Punct}]+"))
            .filter(w -> w.length() > 3)
            .collect(Collectors.toSet());
        Set<String> graphTerms = inMemoryGraph.findRelated("ws_" + workspaceId, queryTerms, 2);

        List<CitationChunk> ranked = byChunkId.values().stream()
            .map(c -> {
                double base = rrfScores.getOrDefault(c.chunkId(), 0.0);
                double graphBoost = 0.0;
                String lower = c.content().toLowerCase();
                for (String term : graphTerms) {
                    if (lower.contains(term)) {
                        graphBoost += 0.01;
                    }
                }
                return new CitationChunk(
                    c.chunkId(), c.documentId(), c.fileName(), c.pageNumber(), c.content(), base + graphBoost
                );
            })
            .sorted(Comparator.comparingDouble(CitationChunk::score).reversed())
            .limit(topK)
            .toList();

        String formatted = ranked.stream()
            .map(c -> "[Source: %s, Page %d]\n%s".formatted(c.fileName(), c.pageNumber(), c.content()))
            .collect(Collectors.joining("\n\n---\n\n"));

        return new RetrievalResult(formatted, ranked);
    }

    private List<DocumentChunk> safeFullTextSearch(long workspaceId, String query, int limit) {
        try {
            return chunkRepo.fullTextSearch(workspaceId, query, limit);
        } catch (Exception e) {
            return List.of();
        }
    }
}
