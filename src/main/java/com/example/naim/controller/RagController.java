package com.example.naim.controller;

import com.example.naim.common.RateLimited;
import com.example.naim.dto.ApiResponse;
import com.example.naim.dto.AskRequest;
import com.example.naim.enums.FeatureEnum;
import com.example.naim.security.SecurityUtils;
import com.example.naim.security.UserPrincipal;
import com.example.naim.service.interfaces.IRagService;
import com.example.naim.service.interfaces.IRedisCacheService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rag")
@RequiredArgsConstructor
public class RagController {

    private final IRagService ragService;
    private final IRedisCacheService redisCache;

    @PostMapping("/upload")
    @RateLimited(feature = FeatureEnum.RAG)
    public ResponseEntity<ApiResponse<String>> uploadPdf(
            @RequestParam("file") MultipartFile file,
            HttpSession session,
            @AuthenticationPrincipal UserPrincipal principal) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null || !originalName.toLowerCase().endsWith(".pdf")) {
            throw new IllegalArgumentException("Only PDF files are allowed");
        }

        String scopeKey = SecurityUtils.resolveScopeKey(principal, session);
        String msg = ragService.extractAndStore(file, scopeKey);
        return ResponseEntity.ok(ApiResponse.ok(msg));
    }

    @PostMapping("/ask")
    @RateLimited(feature = FeatureEnum.RAG)
    public ResponseEntity<ApiResponse<String>> askQuestion(
            @Valid @RequestBody AskRequest request,
            HttpSession session,
            @AuthenticationPrincipal UserPrincipal principal) {
        String scopeKey = SecurityUtils.resolveScopeKey(principal, session);
        if (!ragService.hasDocument(scopeKey)) {
            throw new IllegalArgumentException("Please upload a PDF first");
        }
        String context = ragService.getRelevantContext(scopeKey, request.question());
        return ResponseEntity.ok(ApiResponse.ok(context));
    }

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getStatus(
            HttpSession session,
            @AuthenticationPrincipal UserPrincipal principal) {
        String scopeKey = SecurityUtils.resolveScopeKey(principal, session);
        boolean loaded = ragService.hasDocument(scopeKey);
        String name = loaded ? ragService.getDocumentName(scopeKey) : null;
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
            "hasDocument", loaded,
            "documentName", name != null ? name : "None"
        )));
    }

    @DeleteMapping("/clear")
    public ResponseEntity<ApiResponse<String>> clear(
            HttpSession session,
            @AuthenticationPrincipal UserPrincipal principal) {
        ragService.clearSession(SecurityUtils.resolveScopeKey(principal, session));
        return ResponseEntity.ok(ApiResponse.ok("Session cleared"));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<Map<String, String>>>> getHistory(
            @RequestParam(defaultValue = "ask") String feature,
            HttpSession session,
            @AuthenticationPrincipal UserPrincipal principal) {
        String scopeKey = SecurityUtils.resolveScopeKey(principal, session);
        return ResponseEntity.ok(ApiResponse.ok(redisCache.getConversation(scopeKey, feature)));
    }
}
