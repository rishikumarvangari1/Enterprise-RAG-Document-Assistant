package com.enterprise.embeddingvectordatabase.rag;

/**
 * Structured source citation entry linking an answer's [S1]/[S2] reference
 * back to its retrieved document chunk and relevance metadata.
 */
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
