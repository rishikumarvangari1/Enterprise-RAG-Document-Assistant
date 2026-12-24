package com.enterprise.embeddingvectordatabase.rag;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RagPromptTemplateServiceTest {

    private final RagPromptTemplateService service = new RagPromptTemplateService();

    @Test
    void shouldFormatTaggedContextAndBuildCitations() {
        Document doc1 = new Document("id-1", "Core hours are 10 AM to 4 PM IST.", Map.of("source", "policy.pdf"));
        Document doc2 = new Document("id-2", "Interns receive 2 medical leaves monthly.", Map.of("filename", "leave.txt"));

        String tagged = service.formatTaggedContext(List.of(doc1, doc2), 4000);
        List<StructuredCitation> citations = service.buildCitations(List.of(doc1, doc2));
        List<String> sourceIds = service.buildAvailableSourceIds(List.of(doc1, doc2));

        assertTrue(tagged.contains("[S1] (source=policy.pdf)"));
        assertTrue(tagged.contains("[S2] (source=leave.txt)"));
        assertEquals(List.of("S1", "S2"), sourceIds);
        assertEquals(2, citations.size());
        assertEquals("S1", citations.get(0).sourceId());
        assertEquals("policy.pdf", citations.get(0).sourceName());
    }

    @Test
    void shouldCreateQaAndStructuredPromptsFromTemplates() {
        Prompt qaPrompt = service.createQaPrompt(
                "What are core hours?",
                "[S1] (source=policy.pdf)\nCore hours are 10 AM to 4 PM.",
                null
        );
        assertTrue(qaPrompt.getContents().contains("What are core hours?"));
        assertTrue(qaPrompt.getContents().contains("[S1]"));
        assertTrue(qaPrompt.getContents().contains("No additional conversation context supplied."));

        Prompt structuredPrompt = service.createStructuredPrompt(
                "What are core hours?",
                "[S1] (source=policy.pdf)\nCore hours are 10 AM to 4 PM.",
                "Earlier chat context",
                "JSON_SCHEMA_INSTRUCTIONS"
        );
        assertTrue(structuredPrompt.getContents().contains("JSON_SCHEMA_INSTRUCTIONS"));
        assertTrue(structuredPrompt.getContents().contains("Earlier chat context"));
    }

    @Test
    void shouldFilterBlankAndDuplicateDocumentsAndExtractChunkMetadata() {
        Document blankDoc = new Document("id-blank", "   ", Map.of("source", "empty.pdf"));
        Document validDoc = new Document(
                "id-2",
                "Security audits occur quarterly.",
                Map.of("documentName", "security.pdf", "chunkIndex", 4, "score", 0.91));
        Document duplicateDoc = new Document(
                "id-2-dup",
                "Security audits occur quarterly.",
                Map.of("documentName", "security.pdf", "chunkIndex", 4, "score", 0.91));

        List<Document> inputs = List.of(blankDoc, validDoc, duplicateDoc);
        String tagged = service.formatTaggedContext(inputs, 4000);
        List<StructuredCitation> citations = service.buildCitations(inputs);
        List<String> sourceIds = service.buildAvailableSourceIds(inputs);

        assertEquals(List.of("S1"), sourceIds);
        assertTrue(tagged.startsWith("[S1] (source=security.pdf)"));
        assertEquals(1, citations.size());
        assertEquals("S1", citations.get(0).sourceId());
        assertEquals("security.pdf", citations.get(0).sourceName());
        assertEquals(4, citations.get(0).chunkIndex());
        assertEquals(0.91, citations.get(0).relevanceScore());
    }

    @Test
    void shouldCreateFollowupPromptWithConversationAndConflictRules() {
        Prompt followupPrompt = service.createFollowupPrompt(
                "What about sick leave?",
                "[S1] (source=hr.pdf)\nSick leave is 10 days.",
                "User previously asked about annual PTO."
        );

        String contents = followupPrompt.getContents();
        assertTrue(contents.contains("What about sick leave?"));
        assertTrue(contents.contains("User previously asked about annual PTO."));
        assertTrue(contents.contains("[S1] (source=hr.pdf)"));
    }
}
