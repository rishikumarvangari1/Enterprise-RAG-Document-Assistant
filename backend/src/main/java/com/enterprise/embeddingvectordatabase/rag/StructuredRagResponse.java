package com.enterprise.embeddingvectordatabase.rag;

import java.time.Instant;
import java.util.List;

/**
 * Immutable API response POJO returned by structured RAG generation endpoints.
 */
public record StructuredRagResponse(
        boolean success,
        String question,
        String answer,
        boolean foundInContext,
        double confidenceScore,
        int retrievedDocuments,
        List<StructuredCitation> citations,
        CitationIntegrity citationIntegrity,
        Instant timestamp
) {
    public static StructuredRagResponse noContext(String question) {
        return new StructuredRagResponse(
                true,
                question,
                "No relevant document context was found to answer this question.",
                false,
                0.0,
                0,
                List.of(),
                new CitationIntegrity("NO_CONTEXT", 0, List.of(), List.of(), List.of()),
                Instant.now()
        );
    }
}
