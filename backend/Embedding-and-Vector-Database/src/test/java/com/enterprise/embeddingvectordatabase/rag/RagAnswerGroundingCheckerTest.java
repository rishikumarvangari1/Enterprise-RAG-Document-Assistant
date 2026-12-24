package com.enterprise.embeddingvectordatabase.rag;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RagAnswerGroundingCheckerTest {

    private final RagAnswerGroundingChecker checker = new RagAnswerGroundingChecker();

    @Test
    void overridesFoundInContextWhenAnswerAbstains() {
        assertFalse(checker.resolveFoundInContext(
                true,
                "The severance cap is not mentioned in the provided documents."));
        assertFalse(checker.resolveFoundInContext(
                true,
                "I cannot answer that based on the retrieved context."));
        assertTrue(checker.isAbstentionAnswer("No information available for that date."));
    }

    @Test
    void preservesFalseFlagAndGroundedAnswers() {
        assertFalse(checker.resolveFoundInContext(false, "Core hours are 10 AM to 4 PM [S1]."));
        assertTrue(checker.resolveFoundInContext(true, "Core hours are 10 AM to 4 PM [S1]."));
        assertFalse(checker.isAbstentionAnswer("Core hours are 10 AM to 4 PM [S1]."));
    }
}
