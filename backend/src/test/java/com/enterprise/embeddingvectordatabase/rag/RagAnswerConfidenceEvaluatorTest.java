package com.enterprise.embeddingvectordatabase.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RagAnswerConfidenceEvaluatorTest {

    private final RagAnswerConfidenceEvaluator evaluator = new RagAnswerConfidenceEvaluator();

    @Test
    void returnsZeroWhenNotFoundInContext() {
        CitationIntegrity valid = new CitationIntegrity("VALID", 1, List.of("S1"), List.of(), List.of());
        assertEquals(0.0, evaluator.evaluate(0.95, false, valid));
    }

    @Test
    void preservesValidConfidenceAndClampsBounds() {
        CitationIntegrity valid = new CitationIntegrity("VALID", 1, List.of("S1"), List.of(), List.of());
        assertEquals(0.88, evaluator.evaluate(0.88, true, valid));
        assertEquals(1.0, evaluator.evaluate(1.42, true, valid));
        assertEquals(0.0, evaluator.evaluate(-0.2, true, valid));
        assertEquals(0.0, evaluator.evaluate(Double.NaN, true, valid));
    }

    @Test
    void penalizesMissingAndUnknownCitations() {
        CitationIntegrity missing = new CitationIntegrity("MISSING_CITATIONS", 0, List.of(), List.of(), List.of());
        CitationIntegrity unknown = new CitationIntegrity("UNKNOWN_SOURCE", 1, List.of("S9"), List.of("S9"), List.of());
        CitationIntegrity malformed = new CitationIntegrity("MALFORMED_CITATION", 0, List.of(), List.of(), List.of("[S]"));

        assertEquals(0.65, evaluator.evaluate(0.95, true, missing));
        assertEquals(0.55, evaluator.evaluate(0.95, true, unknown));
        assertEquals(0.45, evaluator.evaluate(0.80, true, malformed));
    }
}
