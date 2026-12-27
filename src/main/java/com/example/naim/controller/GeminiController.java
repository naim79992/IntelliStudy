package com.example.naim.controller;

import com.example.naim.common.RateLimited;
import com.example.naim.dto.*;
import com.example.naim.enums.FeatureEnum;
import com.example.naim.model.User;
import com.example.naim.security.SecurityUtils;
import com.example.naim.security.UserPrincipal;
import com.example.naim.service.interfaces.*;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/gemini")
@RequiredArgsConstructor
public class GeminiController {

    private final AiService                aiService;
    private final IRagService              ragService;
    private final IQuizHistoryService      quizHistory;
    private final ISummarizeHistoryService summarizeHistory;
    private final ITranslateHistoryService translateHistory;
    private final ConversationInterface    conversationService;

    @PostMapping("/ask")
    @RateLimited(feature = FeatureEnum.ASK)
    public ResponseEntity<ApiResponse<String>> ask(
            @Valid @RequestBody AskRequest request,
            HttpSession session,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = (principal != null) ? principal.getUser() : null;
        String scopeKey = SecurityUtils.resolveScopeKey(principal, session);

        String context = ragService.getRelevantContext(scopeKey, request.question());
        String history = conversationService.buildHistoryBlock(user, scopeKey, FeatureEnum.ASK);

        String ans = (context == null || context.isBlank())
            ? aiService.generateResponseWithHistory(history, request.question())
            : aiService.askWithContextAndHistory(context, history, request.question());

        conversationService.saveMessage(user, scopeKey, FeatureEnum.ASK, "user", request.question());
        conversationService.saveMessage(user, scopeKey, FeatureEnum.ASK, "assistant", ans);

        return ResponseEntity.ok(ApiResponse.ok(ans));
    }

    @PostMapping("/summarize")
    @RateLimited(feature = FeatureEnum.SUMMARIZE)
    public ResponseEntity<ApiResponse<String>> summarize(
            @Valid @RequestBody(required = false) SummarizeRequest request,
            HttpSession session,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = (principal != null) ? principal.getUser() : null;
        String scopeKey = SecurityUtils.resolveScopeKey(principal, session);

        String text = (request != null) ? request.text() : null;
        String content = (text != null && !text.isBlank()) ? text : ragService.getFullText(scopeKey);
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("No content provided or uploaded to summarize");
        }

        String res = aiService.summarizePdf(content);
        summarizeHistory.saveHistory(user, scopeKey, res);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }

    @PostMapping("/quiz")
    @RateLimited(feature = FeatureEnum.QUIZ)
    public ResponseEntity<ApiResponse<String>> quiz(
            @Valid @RequestBody(required = false) QuizRequest request,
            HttpSession session,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = (principal != null) ? principal.getUser() : null;
        String scopeKey = SecurityUtils.resolveScopeKey(principal, session);

        String topic = (request != null) ? request.topic() : null;
        String textFromReq = (request != null) ? request.text() : null;
        String res;

        if (topic != null && !topic.isBlank()) {
            String history = conversationService.buildHistoryBlock(user, scopeKey, FeatureEnum.QUIZ);
            res = aiService.generateQuizJsonWithHistory(history, topic);
            conversationService.saveMessage(user, scopeKey, FeatureEnum.QUIZ, "user", "Quiz about: " + topic);
        } else if (textFromReq != null && !textFromReq.isBlank()) {
            res = aiService.generateQuizFromText(textFromReq);
        } else {
            String pdf = ragService.getFullText(scopeKey);
            if (pdf == null || pdf.isBlank()) {
                throw new IllegalArgumentException("No source provided for quiz");
            }
            res = aiService.generateQuizFromText(pdf);
        }

        quizHistory.saveHistory(user, scopeKey, res);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }

    @PostMapping("/translate")
    @RateLimited(feature = FeatureEnum.TRANSLATE)
    public ResponseEntity<ApiResponse<String>> translate(
            @Valid @RequestBody(required = false) TranslateRequest request,
            HttpSession session,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = (principal != null) ? principal.getUser() : null;
        String scopeKey = SecurityUtils.resolveScopeKey(principal, session);

        String text = (request != null) ? request.text() : null;
        String target = (text != null && !text.isBlank()) ? text : ragService.getFullText(scopeKey);
        if (target == null || target.isBlank()) {
            throw new IllegalArgumentException("No content provided or uploaded to translate");
        }

        String res = aiService.translateToBangla(target);
        translateHistory.saveHistory(user, scopeKey, res);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }

    @GetMapping("/usage")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getUsage(
            @RequestParam String feature,
            HttpSession session,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = (principal != null) ? principal.getUser() : null;
        String scopeKey = SecurityUtils.resolveScopeKey(principal, session);

        int remaining = conversationService.getRemainingRequests(user, scopeKey, FeatureEnum.fromValue(feature));
        return ResponseEntity.ok(ApiResponse.ok(Map.of("remaining", remaining)));
    }
}
