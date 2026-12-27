package com.example.naim.service.impl;

import com.example.naim.cef.model.Chunk;
import com.example.naim.service.interfaces.IRagService;
import com.example.naim.service.interfaces.IRedisCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RagServiceImpl implements IRagService {

    private final Map<String, List<Chunk>> documentChunks = new ConcurrentHashMap<>();
    private final Map<String, String>      fullTexts      = new ConcurrentHashMap<>();
    private final Map<String, String>      documentNames  = new ConcurrentHashMap<>();

    private final IRedisCacheService        redisCache;
    private final DocumentParserServiceImpl parserService;
    private final TextChunkingStrategyImpl  chunkingStrategy;

    @Override
    public String extractAndStore(MultipartFile file, String sessionId) throws IOException {
        DocumentParserServiceImpl.ParsedDocument doc = parserService.parsePdf(file);
        String text = doc.text();
        String name = file.getOriginalFilename();

        fullTexts.put(sessionId, text);
        documentNames.put(sessionId, name);
        List<Chunk> chunks = chunkingStrategy.buildChunks(text, sessionId, 900, 150);
        documentChunks.put(sessionId, chunks);

        redisCache.cachePdfText(sessionId, text);
        redisCache.cachePdfName(sessionId, name);
        redisCache.setPdfLoaded(sessionId, true);

        return String.format("PDF '%s' processed: %d pages, %d chunks.", name, doc.pageCount(), chunks.size());
    }

    @Override
    public String getRelevantContext(String sessionId, String query, int topK) {
        ensureChunksLoaded(sessionId);
        List<Chunk> chunks = documentChunks.getOrDefault(sessionId, Collections.emptyList());
        if (chunks.isEmpty()) return "";

        String[] queryTerms = Arrays.stream(query.toLowerCase().split("[\\s\\p{Punct}]+"))
            .filter(t -> t.length() >= 3).distinct().toArray(String[]::new);
        if (queryTerms.length == 0) return "";

        return chunks.stream()
            .map(c -> Map.entry(c, score(c.getText(), queryTerms)))
            .filter(e -> e.getValue() > 0)
            .sorted(Map.Entry.<Chunk, Double>comparingByValue().reversed())
            .limit(topK)
            .map(e -> e.getKey().getText())
            .collect(Collectors.joining("\n\n---\n\n"));
    }

    @Override
    public String getRelevantContext(String sessionId, String query) {
        return getRelevantContext(sessionId, query, 3);
    }

    @Override
    public String getFullText(String sessionId) {
        return fullTexts.computeIfAbsent(sessionId,
            sid -> redisCache.getCachedPdfText(sid).orElse(""));
    }

    @Override
    public String getDocumentName(String sessionId) {
        return documentNames.computeIfAbsent(sessionId,
            sid -> redisCache.getCachedPdfName(sid).orElse("Uploaded Document"));
    }

    @Override
    public boolean hasDocument(String sessionId) {
        List<Chunk> chunks = documentChunks.get(sessionId);
        return (chunks != null && !chunks.isEmpty()) || redisCache.isPdfLoaded(sessionId);
    }

    @Override
    public void clearSession(String sessionId) {
        documentChunks.remove(sessionId);
        fullTexts.remove(sessionId);
        documentNames.remove(sessionId);
        redisCache.clearPdfCache(sessionId);
    }

    private void ensureChunksLoaded(String sessionId) {
        if (documentChunks.containsKey(sessionId)) return;
        redisCache.getCachedPdfText(sessionId).ifPresent(text -> {
            fullTexts.put(sessionId, text);
            documentNames.put(sessionId, redisCache.getCachedPdfName(sessionId).orElse("Cached Document"));
            documentChunks.put(sessionId, chunkingStrategy.buildChunks(text, sessionId, 900, 150));
        });
    }

    private double score(String chunkText, String[] queryTerms) {
        String lower = chunkText.toLowerCase();
        double score = 0;
        for (String term : queryTerms) {
            int count = 0, i = 0;
            while ((i = lower.indexOf(term, i)) != -1) { count++; i += term.length(); }
            if (count > 0) score += count * (1.0 + (term.length() - 3) * 0.15);
        }
        return score;
    }
}
