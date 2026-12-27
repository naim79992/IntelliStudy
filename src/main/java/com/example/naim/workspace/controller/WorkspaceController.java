package com.example.naim.workspace.controller;

import com.example.naim.common.RateLimited;
import com.example.naim.dto.ApiResponse;
import com.example.naim.dto.AskRequest;
import com.example.naim.dto.MessageDto;
import com.example.naim.enums.FeatureEnum;
import com.example.naim.model.User;
import com.example.naim.rag.HybridWorkspaceRetriever;
import com.example.naim.security.SecurityUtils;
import com.example.naim.security.UserPrincipal;
import com.example.naim.service.interfaces.AiService;
import com.example.naim.service.interfaces.ConversationInterface;
import com.example.naim.workspace.model.StudyDocument;
import com.example.naim.workspace.model.StudyWorkspace;
import com.example.naim.workspace.service.WorkspaceDocumentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/workspaces")
@RequiredArgsConstructor
public class WorkspaceController {

    public record CreateWorkspaceRequest(
        @NotBlank(message = "Workspace name is required")
        @Size(max = 150, message = "Workspace name too long")
        String name,
        @Size(max = 500, message = "Description too long")
        String description
    ) {}

    public record WorkspaceResponse(Long id, String name, String description) {
        static WorkspaceResponse from(StudyWorkspace ws) {
            return new WorkspaceResponse(ws.getId(), ws.getName(), ws.getDescription());
        }
    }

    public record DocumentResponse(Long id, String fileName, int pageCount, String status) {
        static DocumentResponse from(StudyDocument doc) {
            return new DocumentResponse(doc.getId(), doc.getFileName(), doc.getPageCount(), doc.getIndexingStatus().name());
        }
    }

    public record WorkspaceAskResponse(String answer, List<HybridWorkspaceRetriever.CitationChunk> citations) {}

    private final WorkspaceDocumentService workspaceService;
    private final HybridWorkspaceRetriever retriever;
    private final AiService aiService;
    private final ConversationInterface conversationService;
    @Qualifier("indexingExecutor")
    private final AsyncTaskExecutor executor;

    @PostMapping
    public ResponseEntity<ApiResponse<WorkspaceResponse>> createWorkspace(
            @Valid @RequestBody CreateWorkspaceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        StudyWorkspace ws = workspaceService.createWorkspace(user, request.name(), request.description());
        return ResponseEntity.ok(ApiResponse.ok(WorkspaceResponse.from(ws)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<WorkspaceResponse>>> listWorkspaces(
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        List<WorkspaceResponse> list = workspaceService.listWorkspaces(user).stream()
            .map(WorkspaceResponse::from)
            .toList();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @PostMapping("/{workspaceId}/documents")
    @RateLimited(feature = FeatureEnum.RAG)
    public ResponseEntity<ApiResponse<DocumentResponse>> uploadDocument(
            @PathVariable Long workspaceId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal principal) throws IOException {
        User user = SecurityUtils.requireUser(principal);
        StudyDocument doc = workspaceService.uploadDocument(user, workspaceId, file);
        return ResponseEntity.ok(ApiResponse.ok(DocumentResponse.from(doc)));
    }

    @GetMapping("/{workspaceId}/documents")
    public ResponseEntity<ApiResponse<List<DocumentResponse>>> listDocuments(
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        List<DocumentResponse> docs = workspaceService.listDocuments(user, workspaceId).stream()
            .map(DocumentResponse::from)
            .toList();
        return ResponseEntity.ok(ApiResponse.ok(docs));
    }

    @DeleteMapping("/documents/{documentId}")
    public ResponseEntity<ApiResponse<String>> deleteDocument(
            @PathVariable Long documentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        workspaceService.deleteDocument(user, documentId);
        return ResponseEntity.ok(ApiResponse.ok("Document deleted"));
    }

    @PostMapping("/{workspaceId}/ask")
    @RateLimited(feature = FeatureEnum.ASK)
    public ResponseEntity<ApiResponse<WorkspaceAskResponse>> askWorkspace(
            @PathVariable Long workspaceId,
            @Valid @RequestBody AskRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        workspaceService.getOwnedWorkspace(user, workspaceId);
        String scope = "ws_" + workspaceId;

        HybridWorkspaceRetriever.RetrievalResult retrieval = retriever.retrieve(workspaceId, request.question(), 4);
        String history = conversationService.buildHistoryBlock(user, scope, FeatureEnum.RAG);
        String answer = retrieval.formattedContext().isBlank()
            ? "I could not find relevant information in this workspace's documents."
            : aiService.askWithContextAndHistory(retrieval.formattedContext(), history, request.question());

        conversationService.saveMessage(user, scope, FeatureEnum.RAG, "user", request.question());
        conversationService.saveMessage(user, scope, FeatureEnum.RAG, "assistant", answer);

        return ResponseEntity.ok(ApiResponse.ok(new WorkspaceAskResponse(answer, retrieval.citations())));
    }

    @PostMapping(value = "/{workspaceId}/ask/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @RateLimited(feature = FeatureEnum.ASK)
    public SseEmitter askWorkspaceStream(
            @PathVariable Long workspaceId,
            @Valid @RequestBody AskRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        workspaceService.getOwnedWorkspace(user, workspaceId);
        String scope = "ws_" + workspaceId;

        SseEmitter emitter = new SseEmitter(60_000L);
        executor.execute(() -> {
            try {
                HybridWorkspaceRetriever.RetrievalResult retrieval = retriever.retrieve(workspaceId, request.question(), 4);
                emitter.send(SseEmitter.event().name("citations").data(retrieval.citations()));

                String history = conversationService.buildHistoryBlock(user, scope, FeatureEnum.RAG);
                String answer = retrieval.formattedContext().isBlank()
                    ? "I could not find relevant information in this workspace's documents."
                    : aiService.askWithContextAndHistory(retrieval.formattedContext(), history, request.question());

                conversationService.saveMessage(user, scope, FeatureEnum.RAG, "user", request.question());
                conversationService.saveMessage(user, scope, FeatureEnum.RAG, "assistant", answer);

                for (String token : answer.split("(?<=\\s)")) {
                    emitter.send(SseEmitter.event().name("token").data(Map.of("text", token)));
                }
                emitter.send(SseEmitter.event().name("done").data("[DONE]"));
                emitter.complete();
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

    @GetMapping("/{workspaceId}/chat/history")
    public ResponseEntity<ApiResponse<List<MessageDto>>> getChatHistory(
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        workspaceService.getOwnedWorkspace(user, workspaceId);
        return ResponseEntity.ok(ApiResponse.ok(
            conversationService.loadMessages(user, "ws_" + workspaceId, FeatureEnum.RAG, 20)
        ));
    }

    @DeleteMapping("/{workspaceId}/chat/history")
    public ResponseEntity<ApiResponse<String>> clearChatHistory(
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        workspaceService.getOwnedWorkspace(user, workspaceId);
        conversationService.clearFeature(user, "ws_" + workspaceId, FeatureEnum.RAG);
        return ResponseEntity.ok(ApiResponse.ok("Chat history cleared"));
    }
}
