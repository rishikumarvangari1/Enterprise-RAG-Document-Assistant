
package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VectorStoreServiceTest {

    @Mock
    private VectorStore vectorStore;

    @InjectMocks
    private VectorStoreService vectorStoreService;

    @Test
    void shouldStoreDocumentSuccessfully() {

        String text = "Spring AI uses pgvector for semantic search.";

        Map<String, Object> metadata =
                Map.of("source", "test");

        vectorStoreService.storeText(text, metadata);

        verify(vectorStore).add(argThat(documents ->
                documents.size() == 1
                && documents.get(0).getText().equals(text)
                && documents.get(0).getMetadata().equals(metadata)
        ));
    }

    @Test
    void shouldReturnSimilarDocuments() {

        String query = "semantic document search";

        Document expectedDocument = new Document(
                "Spring AI uses pgvector for semantic search.",
                Map.of("source", "test")
        );

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of(expectedDocument));

        List<Document> results =
                vectorStoreService.searchSimilarText(query, 5);

        assertEquals(1, results.size());
        assertEquals(
                expectedDocument.getText(),
                results.get(0).getText()
        );

        verify(vectorStore).similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>argThat(
                        request ->
                                request.getQuery().equals(query)
                                && request.getTopK() == 5
                )
        );
    }
}

