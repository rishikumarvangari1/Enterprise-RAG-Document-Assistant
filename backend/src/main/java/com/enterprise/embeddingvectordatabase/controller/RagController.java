package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.rag.CitationIntegrity;
import com.enterprise.embeddingvectordatabase.rag.ExplicitContextChunk;
import com.enterprise.embeddingvectordatabase.rag.RagResponse;
import com.enterprise.embeddingvectordatabase.rag.StructuredRagResponse;
import com.enterprise.embeddingvectordatabase.service.RagService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

@RestController
@RequestMapping("/api/rag")
public class RagController {

    private final RagService ragService;

    public RagController(RagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/ask")
    public RagResponse askQuestion(@RequestBody Map<String, Object> request) {
        RagQueryParams params = parseAndValidateRequest(request);

        if (params.conversationContext() == null || params.conversationContext().isBlank()) {
            if (params.collectionId() == null) {
                return ragService.askQuestion(params.question(), params.topK(), params.similarityThreshold());
            }
            return ragService.askQuestion(
                    params.question(), params.topK(), params.similarityThreshold(), params.collectionId());
        }

        return ragService.askQuestion(
                params.question(),
                params.topK(),
                params.similarityThreshold(),
                params.collectionId(),
                params.conversationContext());
    }

    @PostMapping("/structured")
    public StructuredRagResponse askStructured(@RequestBody Map<String, Object> request) {
        RagQueryParams params = parseAndValidateRequest(request);
        return ragService.askStructured(
                params.question(),
                params.topK(),
                params.similarityThreshold(),
                params.collectionId(),
                params.conversationContext());
    }

    @PostMapping("/ask-with-context")
    public StructuredRagResponse askWithContext(@RequestBody Map<String, Object> request) {
        RagQueryParams params = parseAndValidateRequest(request);
        List<ExplicitContextChunk> chunks = parseExplicitContextChunks(request.get("contextChunks"));
        return ragService.askWithExplicitContext(
                params.question(),
                chunks,
                params.conversationContext());
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamQuestion(@RequestBody Map<String, Object> request) {
        RagQueryParams params = parseAndValidateRequest(request);
        return ragService.streamQuestion(
                params.question(),
                params.topK(),
                params.similarityThreshold(),
                params.collectionId(),
                params.conversationContext());
    }

    @PostMapping("/validate-citations")
    public CitationIntegrity validateCitations(@RequestBody Map<String, Object> request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body cannot be null");
        }
        Object answerObj = request.get("answer");
        if (answerObj != null && !(answerObj instanceof String)) {
            throw new IllegalArgumentException("answer must be a string");
        }
        Object sourceIdsObj = request.get("availableSourceIds");
        if (sourceIdsObj != null && !(sourceIdsObj instanceof List<?>)) {
            throw new IllegalArgumentException("availableSourceIds must be a list");
        }
        List<String> availableSourceIds = new ArrayList<>();
        if (sourceIdsObj instanceof List<?> rawList) {
            for (Object item : rawList) {
                if (item != null) {
                    availableSourceIds.add(String.valueOf(item));
                }
            }
        }
        return ragService.validateCitations((String) answerObj, availableSourceIds);
    }

    @GetMapping("/capabilities")
    public Map<String, Object> capabilities() {
        return Map.of(
                "module", "module-3-ai-rag-answer-generation",
                "promptTemplates", List.of(
                        "prompts/rag-qa.st",
                        "prompts/rag-structured.st",
                        "prompts/rag-followup.st"
                ),
                "structuredOutput", "BeanOutputConverter<StructuredRagPayload> -> StructuredRagResponse",
                "sseEvents", List.of("citations", "token", "integrity", "done"),
                "safeguards", List.of(
                        "RagPromptSanitizer",
                        "CitationIntegrityService",
                        "RagAnswerGroundingChecker",
                        "RagAnswerConfidenceEvaluator"
                )
        );
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "module", "module-3-ai-rag-answer-generation",
                "status", "UP",
                "endpoints", List.of(
                        "/api/rag/ask",
                        "/api/rag/structured",
                        "/api/rag/stream",
                        "/api/rag/ask-with-context",
                        "/api/rag/validate-citations",
                        "/api/rag/capabilities",
                        "/api/rag/health"
                )
        );
    }

    private RagQueryParams parseAndValidateRequest(Map<String, Object> request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body cannot be null");
        }
        Object questionValue = request.containsKey("question")
                ? request.get("question")
                : request.get("query");

        if (questionValue != null && !(questionValue instanceof String)) {
            throw new IllegalArgumentException("Question must be a string");
        }
        String question = (String) questionValue;

        Object topKValue = request.get("topK");
        if (topKValue != null && !(topKValue instanceof Number)) {
            throw new IllegalArgumentException("topK must be a number");
        }
        int topK = topKValue == null ? 5 : ((Number) topKValue).intValue();

        if (topKValue instanceof Number number
                && number.doubleValue() != topK) {
            throw new IllegalArgumentException("topK must be a whole number");
        }

        Object thresholdValue = request.get("similarityThreshold");
        if (thresholdValue != null && !(thresholdValue instanceof Number)) {
            throw new IllegalArgumentException("similarityThreshold must be a number");
        }
        double similarityThreshold = thresholdValue == null ? 0.0 : ((Number) thresholdValue).doubleValue();

        if (!Double.isFinite(similarityThreshold)
                || similarityThreshold < 0.0
                || similarityThreshold > 1.0) {
            throw new IllegalArgumentException(
                    "similarityThreshold must be between 0.0 and 1.0");
        }

        Long collectionId = extractCollectionId(request.get("collectionId"));

        Object contextValue = request.get("context");

        if (contextValue != null && !(contextValue instanceof String)) {
            throw new IllegalArgumentException("context must be a string");
        }

        String conversationContext = (String) contextValue;
        return new RagQueryParams(question, topK, similarityThreshold, collectionId, conversationContext);
    }

    private List<ExplicitContextChunk> parseExplicitContextChunks(Object rawChunks) {
        if (rawChunks == null) {
            return List.of();
        }
        if (!(rawChunks instanceof List<?> list)) {
            throw new IllegalArgumentException("contextChunks must be a list");
        }

        List<ExplicitContextChunk> chunks = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            Object item = list.get(i);
            if (!(item instanceof Map<?, ?> chunkMap)) {
                throw new IllegalArgumentException("Each contextChunk must be an object");
            }
            Object contentObj = chunkMap.containsKey("content")
                    ? chunkMap.get("content")
                    : chunkMap.get("text");
            if (contentObj != null && !(contentObj instanceof String)) {
                throw new IllegalArgumentException("contextChunk content must be a string");
            }
            Object docNameObj = chunkMap.containsKey("documentName")
                    ? chunkMap.get("documentName")
                    : chunkMap.get("source");
            String documentName = docNameObj == null ? null : String.valueOf(docNameObj);

            Object chunkIdxObj = chunkMap.get("chunkIndex");
            if (chunkIdxObj != null && !(chunkIdxObj instanceof Number)) {
                throw new IllegalArgumentException("contextChunk chunkIndex must be a number");
            }
            int chunkIndex = chunkIdxObj == null ? i : ((Number) chunkIdxObj).intValue();

            Object scoreObj = chunkMap.containsKey("similarityScore")
                    ? chunkMap.get("similarityScore")
                    : chunkMap.get("score");
            if (scoreObj != null && !(scoreObj instanceof Number)) {
                throw new IllegalArgumentException("contextChunk similarityScore must be a number");
            }
            double score = scoreObj == null ? 1.0 : ((Number) scoreObj).doubleValue();

            chunks.add(new ExplicitContextChunk(
                    documentName,
                    chunkIndex,
                    (String) contentObj,
                    score
            ));
        }
        return chunks;
    }

    private record RagQueryParams(
            String question,
            int topK,
            double similarityThreshold,
            Long collectionId,
            String conversationContext
    ) {
    }

    private Long extractCollectionId(Object value) {

        if (value == null) {
            return null;
        }

        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException(
                    "collectionId must be a positive whole number");
        }

        try {
            long id = new BigDecimal(number.toString()).longValueExact();

            if (id <= 0) {
                throw new IllegalArgumentException(
                        "collectionId must be a positive whole number");
            }

            return id;
        } catch (NumberFormatException | ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "collectionId must be a positive whole number");
        }
    }
}
