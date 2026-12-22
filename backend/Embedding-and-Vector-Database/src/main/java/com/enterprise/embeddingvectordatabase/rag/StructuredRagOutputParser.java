package com.enterprise.embeddingvectordatabase.rag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Parses LLM structured responses via Spring AI BeanOutputConverter,
 * gracefully stripping markdown code fences or surrounding prose when needed.
 */
@Component
public class StructuredRagOutputParser {

    private static final Logger logger = LoggerFactory.getLogger(StructuredRagOutputParser.class);

    public String getFormatInstructions() {
        return new BeanOutputConverter<>(StructuredRagPayload.class).getFormat();
    }

    public StructuredRagPayload parse(String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) {
            return null;
        }

        BeanOutputConverter<StructuredRagPayload> converter =
                new BeanOutputConverter<>(StructuredRagPayload.class);

        String cleaned = stripMarkdownFences(rawResponse.trim());
        StructuredRagPayload direct = tryConvert(converter, cleaned);
        if (direct != null) {
            return direct;
        }

        String extractedJson = extractFirstJsonObject(cleaned);
        if (extractedJson != null && !extractedJson.equals(cleaned)) {
            return tryConvert(converter, extractedJson);
        }
        return null;
    }

    public String stripMarkdownFences(String text) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline >= 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            } else {
                trimmed = trimmed.replaceFirst("^```[a-zA-Z]*", "");
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    public boolean indicatesAbstention(String answer) {
        if (answer == null || answer.isBlank()) {
            return true;
        }
        String lower = answer.toLowerCase();
        return lower.contains("cannot answer")
                || lower.contains("no relevant document context")
                || lower.contains("does not contain enough information");
    }

    public List<StructuredCitation> filterCitedSources(
            List<StructuredCitation> allCitations,
            List<String> modelCitedIds,
            List<String> inlineCitedIds) {

        List<String> preferredIds = (modelCitedIds != null && !modelCitedIds.isEmpty())
                ? modelCitedIds
                : inlineCitedIds;

        if (preferredIds == null || preferredIds.isEmpty()) {
            return allCitations;
        }

        List<StructuredCitation> matched = allCitations.stream()
                .filter(c -> preferredIds.contains(c.sourceId()))
                .toList();

        return matched.isEmpty() ? allCitations : matched;
    }

    private StructuredRagPayload tryConvert(
            BeanOutputConverter<StructuredRagPayload> converter,
            String candidate) {
        try {
            return converter.convert(candidate);
        } catch (RuntimeException ex) {
            logger.debug("StructuredRagOutputParser could not deserialize candidate JSON: {}", ex.getMessage());
            return null;
        }
    }

    private String extractFirstJsonObject(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1).trim();
        }
        return null;
    }
}
