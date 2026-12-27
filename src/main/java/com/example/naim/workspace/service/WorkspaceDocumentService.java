package com.example.naim.workspace.service;

import com.example.naim.cef.model.Chunk;
import com.example.naim.common.CryptoUtils;
import com.example.naim.ingestion.DocumentParserFactory;
import com.example.naim.model.User;
import com.example.naim.rag.VectorStorePort;
import com.example.naim.service.impl.DocumentParserServiceImpl;
import com.example.naim.service.impl.TextChunkingStrategyImpl;
import com.example.naim.workspace.model.DocumentChunk;
import com.example.naim.workspace.model.OutboxEvent;
import com.example.naim.workspace.model.StudyDocument;
import com.example.naim.workspace.model.StudyWorkspace;
import com.example.naim.workspace.repository.DocumentChunkRepository;
import com.example.naim.workspace.repository.OutboxEventRepository;
import com.example.naim.workspace.repository.StudyDocumentRepository;
import com.example.naim.workspace.repository.StudyWorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class WorkspaceDocumentService {

    private final StudyWorkspaceRepository workspaceRepo;
    private final StudyDocumentRepository documentRepo;
    private final DocumentChunkRepository chunkRepo;
    private final OutboxEventRepository outboxRepo;
    private final DocumentParserFactory parserFactory;
    private final TextChunkingStrategyImpl chunkingStrategy;
    private final VectorStorePort vectorStore;

    @Transactional
    public StudyWorkspace createWorkspace(User user, String name, String description) {
        StudyWorkspace ws = StudyWorkspace.builder()
            .user(user)
            .name(name)
            .description(description)
            .build();
        return workspaceRepo.save(ws);
    }

    public List<StudyWorkspace> listWorkspaces(User user) {
        return workspaceRepo.findByUserOrderByUpdatedAtDesc(user);
    }

    public StudyWorkspace getOwnedWorkspace(User user, Long workspaceId) {
        return workspaceRepo.findByIdAndUser(workspaceId, user)
            .orElseThrow(() -> new IllegalArgumentException("Workspace not found"));
    }

    public List<StudyDocument> listDocuments(User user, Long workspaceId) {
        StudyWorkspace ws = getOwnedWorkspace(user, workspaceId);
        return documentRepo.findByWorkspaceOrderByCreatedAtDesc(ws);
    }

    @Transactional
    public StudyDocument uploadDocument(User user, Long workspaceId, MultipartFile file) throws IOException {
        StudyWorkspace workspace = getOwnedWorkspace(user, workspaceId);

        DocumentParserServiceImpl.ParsedDocument parsed = parserFactory.parse(file);
        String hash = CryptoUtils.sha256Hex(file.getBytes());

        Optional<StudyDocument> existing = documentRepo.findByWorkspaceAndContentHash(workspace, hash);
        if (existing.isPresent()) {
            return existing.get();
        }

        if (parsed.pages().isEmpty()) {
            throw new IllegalArgumentException("Document contains no extractable text");
        }

        StudyDocument doc = StudyDocument.builder()
            .workspace(workspace)
            .fileName(file.getOriginalFilename() != null ? file.getOriginalFilename() : "document.pdf")
            .contentHash(hash)
            .pageCount(parsed.pageCount())
            .indexingStatus(StudyDocument.IndexingStatus.PENDING)
            .build();
        doc = documentRepo.save(doc);

        List<DocumentChunk> chunks = new ArrayList<>();
        int globalIdx = 0;
        for (DocumentParserServiceImpl.PageText page : parsed.pages()) {
            List<Chunk> pageChunks = chunkingStrategy.buildChunks(page.text(), doc.getId().toString(), 900, 150);
            for (Chunk c : pageChunks) {
                chunks.add(DocumentChunk.builder()
                    .document(doc)
                    .chunkIndex(globalIdx++)
                    .pageNumber(page.pageNumber())
                    .content(c.getText())
                    .build());
            }
        }
        chunkRepo.saveAll(chunks);

        outboxRepo.save(OutboxEvent.builder()
            .aggregateType(OutboxEvent.AggregateType.DOCUMENT)
            .aggregateId(doc.getId())
            .eventType(OutboxEvent.EventType.INDEX_DOCUMENT)
            .status(OutboxEvent.Status.PENDING)
            .build());

        return doc;
    }

    @Transactional
    public void deleteDocument(User user, Long documentId) {
        StudyDocument doc = documentRepo.findByIdAndWorkspaceUserId(documentId, user.getId())
            .orElseThrow(() -> new IllegalArgumentException("Document not found"));
        documentRepo.delete(doc);
        vectorStore.deleteByDocumentId(documentId);
    }
}
