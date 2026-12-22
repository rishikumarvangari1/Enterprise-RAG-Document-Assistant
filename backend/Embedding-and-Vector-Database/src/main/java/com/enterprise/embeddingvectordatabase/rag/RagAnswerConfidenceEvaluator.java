package com.enterprise.embeddingvectordatabase.rag;

import org.springframework.stereotype.Component;

/**
 * Evaluates and bounds final RAG answer confidence based on grounding flags
 * and post-generation citation integrity verification.
 */
@Component
public class RagAnswerConfidenceEvaluator {

    public double evaluate(double rawConfidence, boolean foundInContext, CitationIntegrity integrity) {
        if (!foundInContext) {
            return 0.0;
        }

        double bounded = clamp(rawConfidence);
        if (integrity == null || integrity.status() == null) {
            return bounded;
        }

        return switch (integrity.status()) {
            case "VALID", "NO_CONTEXT" -> bounded;
            case "MISSING_CITATIONS" -> clamp(Math.min(bounded - 0.25, 0.65));
            case "UNKNOWN_SOURCE", "MALFORMED_CITATION", "INVALID_CITATIONS" ->
                    clamp(Math.min(bounded - 0.35, 0.55));
            default -> bounded;
        };
    }

    public double clamp(double score) {
        if (!Double.isFinite(score)) {
            return 0.0;
        }
        double clamped = Math.max(0.0, Math.min(1.0, score));
        return Math.round(clamped * 10_000.0) / 10_000.0;
    }
}
