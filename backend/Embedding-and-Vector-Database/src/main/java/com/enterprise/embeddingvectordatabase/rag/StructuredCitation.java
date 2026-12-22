package com.enterprise.embeddingvectordatabase.rag;

public record StructuredCitation(
        String sourceId,
        String documentId,
        String sourceName,
        String excerpt,
        int chunkIndex,
        double relevanceScore
) {
    public StructuredCitation(
            String sourceId,
            String documentId,
            String sourceName,
            String excerpt) {
        this(sourceId, documentId, sourceName, excerpt, 0, 0.0);
    }
}
