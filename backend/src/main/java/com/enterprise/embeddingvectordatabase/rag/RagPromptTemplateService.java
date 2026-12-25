package com.enterprise.embeddingvectordatabase.rag;

import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Module 3 PromptTemplate builder for grounded QA, multi-turn follow-up,
 * and structured JSON RAG outputs.
 */
@Component
public class RagPromptTemplateService {

    private static final String DEFAULT_CONVERSATION_CONTEXT =
            "No additional conversation context supplied.";

    private final Resource qaPromptResource;
    private final Resource structuredPromptResource;
    private final Resource followupPromptResource;
    private RagPromptSanitizer promptSanitizer = new RagPromptSanitizer();

    public RagPromptTemplateService() {
        this(
                new ClassPathResource("prompts/rag-qa.st"),
                new ClassPathResource("prompts/rag-structured.st"),
                new ClassPathResource("prompts/rag-followup.st")
        );
    }

    public RagPromptTemplateService(Resource qaPromptResource, Resource structuredPromptResource) {
        this(
                qaPromptResource,
                structuredPromptResource,
                new ClassPathResource("prompts/rag-followup.st")
        );
    }

    public RagPromptTemplateService(
            Resource qaPromptResource,
            Resource structuredPromptResource,
            Resource followupPromptResource) {
        this.qaPromptResource = qaPromptResource;
        this.structuredPromptResource = structuredPromptResource;
        this.followupPromptResource = followupPromptResource;
    }

    @Autowired(required = false)
    void setPromptSanitizer(RagPromptSanitizer promptSanitizer) {
        if (promptSanitizer != null) {
            this.promptSanitizer = promptSanitizer;
        }
    }

    public Prompt createQaPrompt(
            String question,
            String taggedContext,
            String conversationContext) {

        return renderContextPrompt(qaPromptResource, question, taggedContext, conversationContext);
    }

    public Prompt createFollowupPrompt(
            String question,
            String taggedContext,
            String conversationContext) {

        return renderContextPrompt(followupPromptResource, question, taggedContext, conversationContext);
    }

    private Prompt renderContextPrompt(
            Resource templateResource,
            String question,
            String taggedContext,
            String conversationContext) {

        PromptTemplate template = new PromptTemplate(templateResource);
        String rendered = template.render(Map.of(
                "conversationContext", normalizeConversationContext(conversationContext),
                "context", taggedContext,
                "question", question
        ));
        return new Prompt(rendered.replace("\r\n", "\n"));
    }

    public Prompt createStructuredPrompt(
            String question,
            String taggedContext,
            String conversationContext,
            String formatInstructions) {

        PromptTemplate template = new PromptTemplate(structuredPromptResource);
        String rendered = template.render(Map.of(
                "format", formatInstructions,
                "conversationContext", normalizeConversationContext(conversationContext),
                "context", taggedContext,
                "question", question
        ));
        return new Prompt(rendered.replace("\r\n", "\n"));
    }

    public List<Document> filterEvidenceDocuments(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            return List.of();
        }
        Set<String> seenKeys = new LinkedHashSet<>();
        List<Document> uniqueEvidence = new ArrayList<>(documents.size());
        for (Document doc : documents) {
            if (doc == null || doc.getText() == null || doc.getText().isBlank()) {
                continue;
            }
            String key = extractSourceName(doc)
                    + "|" + extractChunkIndex(doc)
                    + "|" + doc.getText().trim();
            if (seenKeys.add(key)) {
                uniqueEvidence.add(doc);
            }
        }
        return uniqueEvidence;
    }

    public String formatTaggedContext(List<Document> documents, int maxChars) {
        List<Document> evidence = filterEvidenceDocuments(documents);
        if (evidence.isEmpty()) {
            return "";
        }

        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < evidence.size(); i++) {
            Document doc = evidence.get(i);
            String sourceId = "S" + (i + 1);
            String sourceName = extractSourceName(doc);
            if (!builder.isEmpty()) {
                builder.append("\n\n---\n\n");
            }
            builder.append("[").append(sourceId).append("] ")
                    .append("(source=").append(sourceName).append(")\n")
                    .append(promptSanitizer.sanitizeEvidenceText(doc.getText()));
        }

        if (builder.length() > maxChars) {
            return builder.substring(0, maxChars);
        }
        return builder.toString();
    }

    public List<String> buildAvailableSourceIds(List<Document> documents) {
        List<Document> evidence = filterEvidenceDocuments(documents);
        List<String> ids = new ArrayList<>(evidence.size());
        for (int i = 0; i < evidence.size(); i++) {
            ids.add("S" + (i + 1));
        }
        return ids;
    }

    public List<StructuredCitation> buildCitations(List<Document> documents) {
        List<Document> evidence = filterEvidenceDocuments(documents);
        List<StructuredCitation> citations = new ArrayList<>(evidence.size());
        for (int i = 0; i < evidence.size(); i++) {
            Document doc = evidence.get(i);
            String sourceId = "S" + (i + 1);
            String docId = doc.getId() == null ? "" : doc.getId();
            String sourceName = extractSourceName(doc);
            String text = doc.getText() == null ? "" : doc.getText();
            String excerpt = text.length() <= 200 ? text : text.substring(0, 200) + "...";
            int chunkIndex = extractChunkIndex(doc);
            double relevanceScore = extractRelevanceScore(doc);
            citations.add(new StructuredCitation(sourceId, docId, sourceName, excerpt, chunkIndex, relevanceScore));
        }
        return citations;
    }

    private int extractChunkIndex(Document doc) {
        if (doc.getMetadata() == null) {
            return 0;
        }
        Object raw = doc.getMetadata().get("chunkIndex");
        return raw instanceof Number number ? number.intValue() : 0;
    }

    private double extractRelevanceScore(Document doc) {
        if (doc.getMetadata() == null) {
            return 0.0;
        }
        Object score = doc.getMetadata().get("score");
        if (score instanceof Number scoreNum) {
            return clampUnit(scoreNum.doubleValue());
        }
        Object distance = doc.getMetadata().get("distance");
        if (distance instanceof Number distNum) {
            return clampUnit(1.0 - distNum.doubleValue());
        }
        return 0.0;
    }

    private double clampUnit(double value) {
        if (!Double.isFinite(value)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, value));
    }

    private String normalizeConversationContext(String conversationContext) {
        String sanitized = promptSanitizer.sanitizeConversationContext(conversationContext);
        return sanitized.isBlank()
                ? DEFAULT_CONVERSATION_CONTEXT
                : sanitized;
    }

    private String extractSourceName(Document doc) {
        if (doc.getMetadata() == null) {
            return "unknown";
        }
        Object source = doc.getMetadata().get("source");
        if (source == null) {
            source = doc.getMetadata().get("filename");
        }
        if (source == null) {
            source = doc.getMetadata().get("fileName");
        }
        if (source == null) {
            source = doc.getMetadata().get("documentName");
        }
        return source == null ? "unknown" : String.valueOf(source);
    }
}
