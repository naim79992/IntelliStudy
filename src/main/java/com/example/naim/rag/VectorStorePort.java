package com.example.naim.rag;

import java.util.List;

public interface VectorStorePort {

    record VectorChunk(
        long chunkId,
        long workspaceId,
        long documentId,
        String fileName,
        int pageNumber,
        String content,
        float[] vector
    ) {}

    record ScoredChunk(
        long chunkId,
        long documentId,
        String fileName,
        int pageNumber,
        String content,
        double score
    ) {}

    void upsertChunks(List<VectorChunk> chunks);

    List<ScoredChunk> search(long workspaceId, float[] queryVector, int topK);

    void deleteByDocumentId(long documentId);
}
