package com.enterprise.embeddingvectordatabase.rag;

import java.time.Instant;

/**
 * Lightweight audit record summarizing a Module 3 answer generation pass
 * for observability without logging raw user questions or document text.
 */
public record RagGenerationAudit(
        String mode,
        int retrievedCount,
        String citationStatus,
        double confidenceScore,
        long latencyMs,
        Instant recordedAt
) {

    public static RagGenerationAudit of(
            String mode,
            int retrievedCount,
            CitationIntegrity integrity,
            double confidenceScore,
            long latencyNanos) {

        String status = (integrity == null || integrity.status() == null)
                ? "UNKNOWN"
                : integrity.status();
        long ms = Math.max(0L, latencyNanos / 1_000_000L);
        double safeConfidence = Double.isFinite(confidenceScore)
                ? Math.max(0.0, Math.min(1.0, confidenceScore))
                : 0.0;
        return new RagGenerationAudit(
                mode == null ? "UNKNOWN" : mode,
                Math.max(0, retrievedCount),
                status,
                safeConfidence,
                ms,
                Instant.now()
        );
    }

    public String toLogSummary() {
        return String.format(
                "module=module-3 mode=%s retrieved=%d citationStatus=%s confidence=%.2f latencyMs=%d",
                mode,
                retrievedCount,
                citationStatus,
                confidenceScore,
                latencyMs);
    }
}
