package com.enterprise.embeddingvectordatabase.rag;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Sanitizes untrusted retrieved document excerpts and conversation history
 * before PromptTemplate rendering to mitigate embedded prompt-injection directives.
 */
@Component
public class RagPromptSanitizer {

    private static final Pattern CONTROL_CHARS =
            Pattern.compile("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F]");

    private static final Pattern EXCESS_NEWLINES =
            Pattern.compile("\\n{3,}");

    private static final Pattern INJECTION_MARKERS = Pattern.compile(
            "(?i)(<\\|im_start\\|>|<\\|im_end\\|>|<\\|system\\|>|<\\|assistant\\|>|"
                    + "^\\s*###\\s*(system|instruction|override)\\b:?|"
                    + "^\\s*system\\s+override\\s*:|"
                    + "ignore\\s+(all\\s+)?previous\\s+instructions)",
            Pattern.MULTILINE
    );

    public String sanitizeEvidenceText(String text) {
        return sanitize(text);
    }

    public String sanitizeConversationContext(String conversationContext) {
        return sanitize(conversationContext);
    }

    private String sanitize(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String withoutControl = CONTROL_CHARS.matcher(input).replaceAll("");
        String neutralized = INJECTION_MARKERS.matcher(withoutControl)
                .replaceAll("[filtered-directive]");
        return EXCESS_NEWLINES.matcher(neutralized).replaceAll("\n\n").trim();
    }
}
