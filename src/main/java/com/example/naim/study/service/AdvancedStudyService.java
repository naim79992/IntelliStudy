package com.example.naim.study.service;

import com.example.naim.ai.LlmGateway;
import com.example.naim.cef.model.Edge;
import com.example.naim.cef.model.Node;
import com.example.naim.cef.store.GraphStore;
import com.example.naim.common.JsonCleaner;
import com.example.naim.model.User;
import com.example.naim.rag.HybridWorkspaceRetriever;
import com.example.naim.study.model.ConceptMastery;
import com.example.naim.study.model.Flashcard;
import com.example.naim.study.repository.ConceptMasteryRepository;
import com.example.naim.study.repository.FlashcardRepository;
import com.example.naim.workspace.model.DocumentChunk;
import com.example.naim.workspace.model.StudyDocument;
import com.example.naim.workspace.model.StudyWorkspace;
import com.example.naim.workspace.repository.DocumentChunkRepository;
import com.example.naim.workspace.service.WorkspaceDocumentService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdvancedStudyService {

    public record FeynmanResult(
        int accuracyScore,
        String feedback,
        List<String> knowledgeGaps,
        String socraticFollowUp,
        List<HybridWorkspaceRetriever.CitationChunk> citations
    ) {}

    public record HeatNode(String id, String label, String type, double masteryScore, String status, String color) {}
    public record HeatGraphResponse(List<HeatNode> nodes, List<Edge> edges) {}

    public record AutopsyResult(String diagnosisType, String explanation, String correctiveTip, Long createdFlashcardId) {}

    private final WorkspaceDocumentService workspaceService;
    private final HybridWorkspaceRetriever retriever;
    private final DocumentChunkRepository chunkRepo;
    private final ConceptMasteryRepository masteryRepo;
    private final FlashcardRepository flashcardRepo;
    private final GraphStore graphStore;
    private final LlmGateway llmGateway;
    private final ObjectMapper objectMapper;

    @Transactional
    public FeynmanResult evaluateFeynman(User user, Long workspaceId, String concept, String userExplanation) {
        StudyWorkspace ws = workspaceService.getOwnedWorkspace(user, workspaceId);
        HybridWorkspaceRetriever.RetrievalResult retrieval = retriever.retrieve(workspaceId, concept, 4);

        String prompt = """
            You are an encouraging Socratic student evaluating the user's explanation using the Feynman Technique.
            Compare the user's explanation ONLY against the verified document context.
            Return ONLY a JSON object (no markdown):
            {
              "accuracyScore": 0-100,
              "feedback": "Clear constructive feedback",
              "knowledgeGaps": ["Missing or inaccurate point 1"],
              "socraticFollowUp": "A probing follow-up question to deepen understanding",
              "flashcardFront": "Question targeting the biggest gap",
              "flashcardBack": "Concise accurate answer from context"
            }
            CONCEPT: %s
            USER EXPLANATION: %s
            VERIFIED CONTEXT:
            %s
            """.formatted(concept, userExplanation, retrieval.formattedContext());

        String raw = JsonCleaner.stripMarkdownFences(llmGateway.generateText(prompt));
        try {
            JsonNode json = objectMapper.readTree(raw);
            int score = json.path("accuracyScore").asInt(50);
            String feedback = json.path("feedback").asText("");
            String followUp = json.path("socraticFollowUp").asText("");
            List<String> gaps = new ArrayList<>();
            json.path("knowledgeGaps").forEach(n -> gaps.add(n.asText()));

            updateMastery(user, ws, concept, score >= 70);

            if (score < 80) {
                String front = json.path("flashcardFront").asText("Explain " + concept);
                String back = json.path("flashcardBack").asText(feedback);
                flashcardRepo.save(Flashcard.builder()
                    .user(user).workspace(ws).conceptLabel(concept)
                    .front(front).back(back).nextReviewAt(LocalDateTime.now())
                    .build());
            }

            return new FeynmanResult(score, feedback, gaps, followUp, retrieval.citations());
        } catch (Exception e) {
            log.warn("Feynman JSON parse fallback: {}", e.getMessage());
            return new FeynmanResult(50, raw, List.of(), "Could you explain that with a concrete example?", retrieval.citations());
        }
    }

    public HeatGraphResponse getMasteryHeatGraph(User user, Long workspaceId) {
        StudyWorkspace ws = workspaceService.getOwnedWorkspace(user, workspaceId);
        String graphKey = "ws_" + workspaceId;

        List<Node> nodes = graphStore.findNodesByDocId(graphKey);
        List<Edge> edges = graphStore.findEdgesByDocId(graphKey);

        Map<String, ConceptMastery> masteryMap = masteryRepo.findByUserAndWorkspace(user, ws).stream()
            .collect(Collectors.toMap(m -> m.getConceptLabel().toLowerCase(), m -> m, (a, b) -> a));

        List<HeatNode> heatNodes = nodes.stream().map(n -> {
            ConceptMastery m = masteryMap.get(n.getLabel().toLowerCase());
            double score = (m != null) ? m.getMasteryScore() : 0.0;
            String status = (m != null) ? m.getStatus().name() : "WEAK";
            String color = switch (status) {
                case "MASTERED" -> "#10b981";
                case "LEARNING" -> "#f59e0b";
                default -> "#ef4444";
            };
            return new HeatNode(n.getId(), n.getLabel(), n.getType(), score, status, color);
        }).toList();

        return new HeatGraphResponse(heatNodes, edges);
    }

    public String synthesizeCrossDocument(User user, Long workspaceId) {
        List<StudyDocument> docs = workspaceService.listDocuments(user, workspaceId);
        if (docs.size() < 2) {
            throw new IllegalArgumentException("Upload at least 2 documents in this workspace to run cross-document synthesis");
        }

        StringBuilder corpus = new StringBuilder();
        for (StudyDocument doc : docs.stream().limit(5).toList()) {
            List<DocumentChunk> chunks = chunkRepo.findByDocumentOrderByChunkIndexAsc(doc);
            String sample = chunks.stream().limit(4).map(DocumentChunk::getContent).collect(Collectors.joining("\n"));
            corpus.append("=== DOCUMENT: ").append(doc.getFileName()).append(" ===\n")
                  .append(sample.substring(0, Math.min(sample.length(), 3000))).append("\n\n");
        }

        String prompt = """
            Analyze the multiple documents below. Identify:
            1. **Key Cross-Document Connections** (shared themes or complementary concepts)
            2. **Contradictions or Differences** (where documents disagree or present different assumptions)
            3. **Unified Study Takeaway**
            DOCUMENTS:
            %s
            """.formatted(corpus);

        return llmGateway.generateText(prompt);
    }

    @Transactional
    public AutopsyResult performMistakeAutopsy(User user, Long workspaceId, String concept, String question, String userAnswer, String correctAnswer) {
        StudyWorkspace ws = workspaceService.getOwnedWorkspace(user, workspaceId);
        HybridWorkspaceRetriever.RetrievalResult retrieval = retriever.retrieve(workspaceId, concept + " " + question, 3);

        String prompt = """
            Perform a cognitive mistake autopsy on the student's wrong quiz answer.
            Return ONLY JSON (no markdown):
            {
              "diagnosisType": "CONCEPTUAL_GAP|MISREADING|EDGE_CASE_CONFUSION",
              "explanation": "Why the user's answer is wrong and why the correct answer holds",
              "correctiveTip": "Short memorable rule to avoid this mistake"
            }
            QUESTION: %s
            USER ANSWER: %s
            CORRECT ANSWER: %s
            CONTEXT: %s
            """.formatted(question, userAnswer, correctAnswer, retrieval.formattedContext());

        updateMastery(user, ws, concept, false);

        String raw = JsonCleaner.stripMarkdownFences(llmGateway.generateText(prompt));
        try {
            JsonNode json = objectMapper.readTree(raw);
            String diagnosis = json.path("diagnosisType").asText("CONCEPTUAL_GAP");
            String explanation = json.path("explanation").asText("");
            String tip = json.path("correctiveTip").asText("");

            Flashcard card = flashcardRepo.save(Flashcard.builder()
                .user(user).workspace(ws).conceptLabel(concept)
                .front(question)
                .back(correctAnswer + "\n\nTip: " + tip)
                .nextReviewAt(LocalDateTime.now())
                .build());

            return new AutopsyResult(diagnosis, explanation, tip, card.getId());
        } catch (Exception e) {
            return new AutopsyResult("CONCEPTUAL_GAP", raw, "Review this concept in your notes.", null);
        }
    }

    public List<Flashcard> getDueFlashcards(User user) {
        return flashcardRepo.findByUserAndNextReviewAtLessThanEqualOrderByNextReviewAtAsc(user, LocalDateTime.now());
    }

    @Transactional
    public Flashcard reviewFlashcard(User user, Long flashcardId, int quality) {
        Flashcard card = flashcardRepo.findByIdAndUser(flashcardId, user)
            .orElseThrow(() -> new IllegalArgumentException("Flashcard not found"));

        Sm2Scheduler.ScheduleResult next = Sm2Scheduler.computeNext(
            card.getEaseFactor(), card.getIntervalDays(), card.getRepetitions(), quality
        );
        card.setEaseFactor(next.easeFactor());
        card.setIntervalDays(next.intervalDays());
        card.setRepetitions(next.repetitions());
        card.setNextReviewAt(next.nextReviewAt());
        flashcardRepo.save(card);

        updateMastery(user, card.getWorkspace(), card.getConceptLabel(), quality >= 3);
        return card;
    }

    public String generateMicroPodcast(User user, Long workspaceId, String topic, String language) {
        workspaceService.getOwnedWorkspace(user, workspaceId);
        HybridWorkspaceRetriever.RetrievalResult retrieval = retriever.retrieve(workspaceId, topic, 5);

        String lang = (language == null || language.isBlank()) ? "Bangla + English (Banglish-friendly natural academic)" : language;
        String prompt = """
            Create an engaging 2-minute dual-host study podcast script (Host A:Curious Learner, Host B:Expert Mentor)
            explaining the topic below based strictly on the document context.
            Language: %s
            Topic: %s
            Context:
            %s
            """.formatted(lang, topic, retrieval.formattedContext());

        return llmGateway.generateText(prompt);
    }

    private void updateMastery(User user, StudyWorkspace ws, String concept, boolean success) {
        ConceptMastery mastery = masteryRepo.findByUserAndWorkspaceAndConceptLabelIgnoreCase(user, ws, concept)
            .orElseGet(() -> ConceptMastery.builder().user(user).workspace(ws).conceptLabel(concept).build());

        int attempts = mastery.getAttempts() + 1;
        int correct = mastery.getCorrectCount() + (success ? 1 : 0);
        double score = (double) correct / attempts;

        mastery.setAttempts(attempts);
        mastery.setCorrectCount(correct);
        mastery.setMasteryScore(score);
        mastery.setStatus(
            score >= 0.8 ? ConceptMastery.MasteryStatus.MASTERED
                : score >= 0.5 ? ConceptMastery.MasteryStatus.LEARNING
                : ConceptMastery.MasteryStatus.WEAK
        );
        masteryRepo.save(mastery);
    }
}
