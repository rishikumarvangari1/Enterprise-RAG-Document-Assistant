package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.rag.RagResponse;
import com.enterprise.embeddingvectordatabase.collection.DocumentCollectionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RagServiceContextAwareTest {

    @Mock
    private VectorStoreService vectorStoreService;

    @Mock
    private ChatModel chatModel;

    @Mock
    private DocumentCollectionService collectionService;

    private RagService ragService;

    @BeforeEach
    void setUp() {
        ragService = new RagService(vectorStoreService, chatModel);
    }

    @Test
    void shouldRestrictRetrievalToRequestedCollection() {
        RagService collectionAwareService = new RagService(
                vectorStoreService,
                chatModel,
                collectionService,
                null,
                null,
                null,
                null);

        when(vectorStoreService.searchSimilarText(
                "Collection-specific question?",
                1,
                42L,
                0.0)).thenReturn(List.of());

        RagResponse response = collectionAwareService.askQuestion(
                "Collection-specific question?",
                1,
                0.0,
                42L,
                null);

        assertTrue(response.success());
        assertEquals(0, response.retrievedDocuments());
        verify(collectionService).findById(42L);
        verify(vectorStoreService).searchSimilarText(
                "Collection-specific question?",
                1,
                42L,
                0.0);
    }
    @Test
    void shouldEnrichRetrievalQueryWithConversationContext() {
        String expectedQuery = "Conversation context:\n"
                + "We are discussing Spring AI.\n"
                + "Current question:\n"
                + "Which vector database does it support?";

        when(vectorStoreService.searchSimilarText(
                expectedQuery, 1, 0.0)).thenReturn(List.of());

        RagResponse response = ragService.askQuestion(
                "Which vector database does it support?",
                1,
                0.0,
                null,
                "We are discussing Spring AI.");

        assertTrue(response.success());
        verify(vectorStoreService).searchSimilarText(expectedQuery, 1, 0.0);
    }

    @Test
    void shouldTruncateConversationContextToConfiguredMaximum() {
        ReflectionTestUtils.setField(
                ragService, "maximumConversationContextChars", 10);

        String expectedQuery = "Conversation context:\n"
                + "1234567890\n"
                + "Current question:\n"
                + "Follow-up?";

        when(vectorStoreService.searchSimilarText(
                expectedQuery, 1, 0.0)).thenReturn(List.of());

        ragService.askQuestion(
                "Follow-up?",
                1,
                0.0,
                null,
                "123456789012345");

        verify(vectorStoreService).searchSimilarText(expectedQuery, 1, 0.0);
    }

    @Test
    void shouldIgnoreConversationContextWhenFeatureIsDisabled() {
        ReflectionTestUtils.setField(ragService, "contextAwareEnabled", false);

        when(vectorStoreService.searchSimilarText(
                "What is RAG?", 1, 0.0)).thenReturn(List.of());

        ragService.askQuestion(
                "What is RAG?",
                1,
                0.0,
                null,
                "Earlier conversation details");

        verify(vectorStoreService).searchSimilarText("What is RAG?", 1, 0.0);
    }

    @Test
    void shouldPreserveOriginalQuestionInResponseWhenContextIsUsed() {
        when(vectorStoreService.searchSimilarText(
                "Conversation context:\nAbout RAG\nCurrent question:\nExplain it.",
                1,
                0.0)).thenReturn(List.of());

        RagResponse response = ragService.askQuestion(
                "Explain it.",
                1,
                0.0,
                null,
                "About RAG");

        assertEquals("Explain it.", response.question());
    }

    @Test
    void shouldTreatBlankConversationContextAsAbsent() {
        when(vectorStoreService.searchSimilarText(
                "What is RAG?", 1, 0.0)).thenReturn(List.of());

        ragService.askQuestion("What is RAG?", 1, 0.0, null, "   ");

        verify(vectorStoreService).searchSimilarText("What is RAG?", 1, 0.0);
    }

    @Test
    void shouldLimitCombinedRetrievedContextTo16000Characters() {
        String firstDocument = "A".repeat(10000);
        String secondDocument = "B".repeat(10000);

        List<Document> documents = List.of(
                new Document("doc-1", firstDocument, Map.of()),
                new Document("doc-2", secondDocument, Map.of())
        );

        String context = ReflectionTestUtils.invokeMethod(
                ragService, "buildBoundedContext", documents);

        assertEquals(16000, context.length());
        assertTrue(context.startsWith(firstDocument));
    }

    @Test
    void shouldPreserveRetrievedContextAtExact16000CharacterBoundary() {
        String documentText = "A".repeat(16000);

        List<Document> documents = List.of(
                new Document("doc-1", documentText, Map.of())
        );

        String context = ReflectionTestUtils.invokeMethod(
                ragService, "buildBoundedContext", documents);

        assertEquals(documentText, context);
        assertEquals(16000, context.length());
    }

    @Test
    void shouldIgnoreBlankRetrievedDocumentText() {
        List<Document> documents = List.of(
                new Document("doc-1", "Useful document content", Map.of()),
                new Document("doc-2", "   ", Map.of())
        );

        String context = ReflectionTestUtils.invokeMethod(
                ragService, "buildBoundedContext", documents);

        assertEquals("Useful document content", context);
    }

    @Test
    void shouldPreserveSourceSnippetAtExact200CharacterBoundary() {
        String original = "S".repeat(200);

        String snippet = ReflectionTestUtils.invokeMethod(
                ragService, "truncateSnippet", original);

        assertEquals(original, snippet);
        assertEquals(200, snippet.length());
    }

    @Test
    void shouldTruncateSourceSnippetLongerThan200Characters() {
        String original = "S".repeat(201);

        String snippet = ReflectionTestUtils.invokeMethod(
                ragService, "truncateSnippet", original);

        assertEquals(203, snippet.length());
        assertEquals("S".repeat(200) + "...", snippet);
    }

    @Test
    void shouldPropagateVectorSearchFailure() {
        RuntimeException failure = new RuntimeException("Vector database unavailable");

        when(vectorStoreService.searchSimilarText("Failure question?", 1, 0.0))
                .thenThrow(failure);

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> ragService.askQuestion("Failure question?", 1, 0.0));

        assertSame(failure, thrown);
        verifyNoInteractions(chatModel);
    }

    @Test
    void shouldPropagateCollectionLookupFailure() {
        RuntimeException failure = new RuntimeException("Collection lookup unavailable");

        RagService collectionAwareService = new RagService(
                vectorStoreService,
                chatModel,
                collectionService,
                null,
                null,
                null,
                null);

        when(collectionService.findById(42L)).thenThrow(failure);

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> collectionAwareService.askQuestion(
                        "Collection failure question?", 1, 0.0, 42L, null));

        assertSame(failure, thrown);
        verifyNoInteractions(vectorStoreService, chatModel);
    }}