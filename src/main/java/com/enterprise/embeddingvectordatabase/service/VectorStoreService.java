package com.enterprise.embeddingvectordatabase.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class VectorStoreService {

    private final VectorStore vectorStore;

    public VectorStoreService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    // Store text and its metadata in PostgreSQL pgvector
    public void storeText(String text, Map<String, Object> metadata) {

        Document document = new Document(text, metadata);

        vectorStore.add(List.of(document));
    }

    // Search for similar documents
    public List<Document> searchSimilarText(String query, int topK) {

        SearchRequest searchRequest = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .build();

        return vectorStore.similaritySearch(searchRequest);
    }
}