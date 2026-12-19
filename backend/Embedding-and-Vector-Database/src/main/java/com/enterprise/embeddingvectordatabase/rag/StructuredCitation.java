package com.enterprise.embeddingvectordatabase.rag;

public record StructuredCitation(
        String sourceId,
        String documentId,
        String sourceName,
        String excerpt
) {
}
