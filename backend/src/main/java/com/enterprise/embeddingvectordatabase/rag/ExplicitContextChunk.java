package com.enterprise.embeddingvectordatabase.rag;

import org.springframework.ai.document.Document;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Input chunk DTO allowing callers or Module 5 integrations to pass
 * pre-retrieved document excerpts directly to Module 3 RAG answer generation.
 */
public record ExplicitContextChunk(
        String documentName,
        int chunkIndex,
        String content,
        double similarityScore
) {

    public ExplicitContextChunk {
        documentName = (documentName == null || documentName.isBlank())
                ? "explicit-context"
                : documentName.trim();
        chunkIndex = Math.max(0, chunkIndex);
        content = content == null ? "" : content.trim();
        similarityScore = Double.isFinite(similarityScore)
                ? Math.max(0.0, Math.min(1.0, similarityScore))
                : 0.0;
    }

    public boolean hasContent() {
        return content != null && !content.isBlank();
    }

    public Document toDocument(int fallbackDocumentId) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("documentId", String.valueOf(Math.max(1, fallbackDocumentId)));
        metadata.put("documentName", documentName);
        metadata.put("source", documentName);
        metadata.put("chunkIndex", chunkIndex);
        metadata.put("score", similarityScore);
        return new Document(content, metadata);
    }
}
