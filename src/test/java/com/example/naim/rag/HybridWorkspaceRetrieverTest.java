package com.example.naim.rag;

import com.example.naim.ai.LlmGateway;
import com.example.naim.cef.store.duckdb.InMemoryGraph;
import com.example.naim.workspace.model.DocumentChunk;
import com.example.naim.workspace.model.StudyDocument;
import com.example.naim.workspace.repository.DocumentChunkRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HybridWorkspaceRetrieverTest {

    @Mock private VectorStorePort vectorStore;
    @Mock private DocumentChunkRepository chunkRepo;
    @Mock private InMemoryGraph inMemoryGraph;
    @Mock private LlmGateway llmGateway;

    @InjectMocks private HybridWorkspaceRetriever retriever;

    @Test
    void retrieveCombinesVectorAndFullTextWithCitations() {
        when(llmGateway.embed("virtual memory")).thenReturn(new float[]{0.1f, 0.2f});
        when(vectorStore.search(eq(1L), any(), anyInt())).thenReturn(List.of(
            new VectorStorePort.ScoredChunk(10L, 100L, "os.pdf", 4, "Virtual memory uses paging.", 0.92)
        ));
        StudyDocument doc = StudyDocument.builder().id(100L).fileName("os.pdf").build();
        when(chunkRepo.fullTextSearch(eq(1L), eq("virtual memory"), anyInt())).thenReturn(List.of(
            DocumentChunk.builder().id(10L).document(doc).pageNumber(4).content("Virtual memory uses paging.").build()
        ));
        when(inMemoryGraph.findRelated(eq("ws_1"), anyCollection(), eq(2))).thenReturn(Set.of("paging"));

        HybridWorkspaceRetriever.RetrievalResult res = retriever.retrieve(1L, "virtual memory", 3);

        assertEquals(1, res.citations().size());
        assertTrue(res.formattedContext().contains("[Source: os.pdf, Page 4]"));
    }

    @Test
    void retrieveFallsBackToTopChunksOnBroadOverviewQuery() {
        when(llmGateway.embed("what is this about")).thenReturn(new float[]{0.1f});
        when(vectorStore.search(eq(1L), any(), anyInt())).thenReturn(List.of());
        when(chunkRepo.fullTextSearch(eq(1L), anyString(), anyInt())).thenReturn(List.of());

        StudyDocument doc = StudyDocument.builder().id(200L).fileName("notes.pdf").build();
        when(chunkRepo.findTop6ByDocumentWorkspaceIdOrderByDocumentIdAscChunkIndexAsc(1L)).thenReturn(List.of(
            DocumentChunk.builder().id(20L).document(doc).pageNumber(1).content("Introduction to Java 21.").build()
        ));
        when(inMemoryGraph.findRelated(eq("ws_1"), anyCollection(), eq(2))).thenReturn(Set.of());

        HybridWorkspaceRetriever.RetrievalResult res = retriever.retrieve(1L, "what is this about", 3);

        assertEquals(1, res.citations().size());
        assertTrue(res.formattedContext().contains("Introduction to Java 21."));
    }
}
