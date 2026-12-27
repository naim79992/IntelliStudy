package com.example.naim.workspace.repository;

import com.example.naim.workspace.model.DocumentChunk;
import com.example.naim.workspace.model.StudyDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, Long> {
    List<DocumentChunk> findByDocumentOrderByChunkIndexAsc(StudyDocument document);

    List<DocumentChunk> findTop6ByDocumentWorkspaceIdOrderByDocumentIdAscChunkIndexAsc(Long workspaceId);

    @Query(value = """
        SELECT dc.* FROM document_chunks dc
        JOIN study_documents sd ON dc.document_id = sd.id
        WHERE sd.workspace_id = :workspaceId
          AND MATCH(dc.content) AGAINST(:query IN NATURAL LANGUAGE MODE)
        LIMIT :limit
        """, nativeQuery = true)
    List<DocumentChunk> fullTextSearch(
        @Param("workspaceId") Long workspaceId,
        @Param("query") String query,
        @Param("limit") int limit
    );
}
