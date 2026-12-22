package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.rag.RagResponse;
import com.enterprise.embeddingvectordatabase.rag.StructuredRagResponse;
import com.enterprise.embeddingvectordatabase.service.RagService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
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

    private record RagQueryParams(
            String question,
            int topK,
            double similarityThreshold,
            Long collectionId,
            String conversationContext
    ) {
    }
}
