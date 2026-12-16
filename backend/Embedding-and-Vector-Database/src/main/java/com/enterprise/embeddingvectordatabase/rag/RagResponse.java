package com.enterprise.embeddingvectordatabase.rag;

import java.util.List;
import java.util.Map;

public record RagResponse(
        boolean success,
        String question,
        String answer,
        int retrievedDocuments,
        List<Map<String, Object>> sources
) {
}
