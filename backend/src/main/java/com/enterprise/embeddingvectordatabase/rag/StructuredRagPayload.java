package com.enterprise.embeddingvectordatabase.rag;

import java.util.List;

/**
 * Target schema POJO bound by Spring AI BeanOutputConverter
 * when generating structured RAG JSON answers.
 */
public record StructuredRagPayload(
        String answer,
        List<String> citedSourceIds,
        boolean foundInContext,
        double confidenceScore
) {
}
