package com.enterprise.embeddingvectordatabase.rag;

import java.util.List;
import java.util.Map;

public record RagResponse(
        boolean success,
        String question,
        String answer,
        int retrievedDocuments,
        List<Map<String, Object>> sources,
        CitationIntegrity citationIntegrity
) {
    // Backward-compatible constructor for existing callers and tests.
    public RagResponse(
            boolean success,
            String question,
            String answer,
            int retrievedDocuments,
            List<Map<String, Object>> sources) {
        this(
                success,
                question,
                answer,
                retrievedDocuments,
                sources,
                new CitationIntegrity(
                        "NOT_APPLICABLE",
                        0,
                        List.of(),
                        List.of(),
                        List.of())
        );
    }
}
