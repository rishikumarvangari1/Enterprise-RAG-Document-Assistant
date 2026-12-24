package com.enterprise.embeddingvectordatabase.rag;

import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Reconciles model-reported foundInContext flags against answer text
 * so abstention responses are never misclassified as grounded answers.
 */
@Component
public class RagAnswerGroundingChecker {

    private static final List<String> EXTRA_ABSTENTION_MARKERS = List.of(
            "not mentioned in the provided",
            "no information available",
            "unable to verify from the context",
            "not specified in the retrieved"
    );

    private final StructuredRagOutputParser outputParser;

    public RagAnswerGroundingChecker() {
        this(new StructuredRagOutputParser());
    }

    public RagAnswerGroundingChecker(StructuredRagOutputParser outputParser) {
        this.outputParser = outputParser == null ? new StructuredRagOutputParser() : outputParser;
    }

    public boolean isAbstentionAnswer(String answer) {
        if (outputParser.indicatesAbstention(answer)) {
            return true;
        }
        String lower = answer.toLowerCase();
        return EXTRA_ABSTENTION_MARKERS.stream().anyMatch(lower::contains);
    }

    public boolean resolveFoundInContext(boolean modelFoundFlag, String answer) {
        if (!modelFoundFlag) {
            return false;
        }
        return !isAbstentionAnswer(answer);
    }
}
