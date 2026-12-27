package com.example.naim.study.controller;

import com.example.naim.common.RateLimited;
import com.example.naim.dto.ApiResponse;
import com.example.naim.enums.FeatureEnum;
import com.example.naim.model.User;
import com.example.naim.security.SecurityUtils;
import com.example.naim.security.UserPrincipal;
import com.example.naim.study.model.Flashcard;
import com.example.naim.study.service.AdvancedStudyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/study")
@RequiredArgsConstructor
public class AdvancedStudyController {

    public record FeynmanRequest(
        @NotBlank(message = "Concept is required") @Size(max = 200) String concept,
        @NotBlank(message = "Explanation is required") @Size(max = 5000) String explanation
    ) {}

    public record AutopsyRequest(
        @NotBlank @Size(max = 200) String concept,
        @NotBlank @Size(max = 2000) String question,
        @NotBlank @Size(max = 1000) String userAnswer,
        @NotBlank @Size(max = 1000) String correctAnswer
    ) {}

    public record FlashcardReviewRequest(@Min(0) @Max(5) int quality) {}

    public record PodcastRequest(
        @NotBlank @Size(max = 300) String topic,
        @Size(max = 50) String language
    ) {}

    public record FlashcardResponse(
        Long id,
        String conceptLabel,
        String front,
        String back,
        double easeFactor,
        int intervalDays,
        int repetitions,
        LocalDateTime nextReviewAt
    ) {
        static FlashcardResponse from(Flashcard c) {
            return new FlashcardResponse(
                c.getId(), c.getConceptLabel(), c.getFront(), c.getBack(),
                c.getEaseFactor(), c.getIntervalDays(), c.getRepetitions(), c.getNextReviewAt()
            );
        }
    }

    private final AdvancedStudyService studyService;

    @PostMapping("/workspaces/{workspaceId}/feynman")
    @RateLimited(feature = FeatureEnum.ASK)
    public ResponseEntity<ApiResponse<AdvancedStudyService.FeynmanResult>> feynman(
            @PathVariable Long workspaceId,
            @Valid @RequestBody FeynmanRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        return ResponseEntity.ok(ApiResponse.ok(
            studyService.evaluateFeynman(user, workspaceId, request.concept(), request.explanation())
        ));
    }

    @GetMapping("/workspaces/{workspaceId}/heat-graph")
    public ResponseEntity<ApiResponse<AdvancedStudyService.HeatGraphResponse>> heatGraph(
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        return ResponseEntity.ok(ApiResponse.ok(studyService.getMasteryHeatGraph(user, workspaceId)));
    }

    @PostMapping("/workspaces/{workspaceId}/synthesize")
    @RateLimited(feature = FeatureEnum.SUMMARIZE)
    public ResponseEntity<ApiResponse<String>> synthesize(
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        return ResponseEntity.ok(ApiResponse.ok(studyService.synthesizeCrossDocument(user, workspaceId)));
    }

    @PostMapping("/workspaces/{workspaceId}/autopsy")
    @RateLimited(feature = FeatureEnum.QUIZ)
    public ResponseEntity<ApiResponse<AdvancedStudyService.AutopsyResult>> autopsy(
            @PathVariable Long workspaceId,
            @Valid @RequestBody AutopsyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        return ResponseEntity.ok(ApiResponse.ok(studyService.performMistakeAutopsy(
            user, workspaceId, request.concept(), request.question(), request.userAnswer(), request.correctAnswer()
        )));
    }

    @GetMapping("/flashcards/due")
    public ResponseEntity<ApiResponse<List<FlashcardResponse>>> dueFlashcards(
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        List<FlashcardResponse> cards = studyService.getDueFlashcards(user).stream()
            .map(FlashcardResponse::from)
            .toList();
        return ResponseEntity.ok(ApiResponse.ok(cards));
    }

    @PostMapping("/flashcards/{flashcardId}/review")
    public ResponseEntity<ApiResponse<FlashcardResponse>> reviewFlashcard(
            @PathVariable Long flashcardId,
            @Valid @RequestBody FlashcardReviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        return ResponseEntity.ok(ApiResponse.ok(
            FlashcardResponse.from(studyService.reviewFlashcard(user, flashcardId, request.quality()))
        ));
    }

    @PostMapping("/workspaces/{workspaceId}/podcast")
    @RateLimited(feature = FeatureEnum.ASK)
    public ResponseEntity<ApiResponse<String>> podcast(
            @PathVariable Long workspaceId,
            @Valid @RequestBody PodcastRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = SecurityUtils.requireUser(principal);
        return ResponseEntity.ok(ApiResponse.ok(
            studyService.generateMicroPodcast(user, workspaceId, request.topic(), request.language())
        ));
    }
}
