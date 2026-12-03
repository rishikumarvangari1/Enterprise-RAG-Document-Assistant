package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.rag.RagResponse;
import com.enterprise.embeddingvectordatabase.service.RagService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

        Object thresholdValue = request.get("similarityThreshold");
        if (thresholdValue != null && !(thresholdValue instanceof Number)) {
            throw new IllegalArgumentException("similarityThreshold must be a number");
        }
        double similarityThreshold = thresholdValue == null ? 0.0 : ((Number) thresholdValue).doubleValue();

        return ragService.askQuestion(question, topK, similarityThreshold);
    }
}
