package com.enterprise.embeddingvectordatabase.rag;

import java.util.List;

/**
 * Schema record used by Spring AI BeanOutputConverter to constrain LLM JSON output.
 */
public record StructuredRagPayload(
        String answer,
        List<String> citedSourceIds,
        boolean foundInContext,
        double confidenceScore
) {
}
