
package com.enterprise.embeddingvectordatabase.controller;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import com.enterprise.embeddingvectordatabase.service.DocumentProcessingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;

import org.springframework.ai.document.Document;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documents")
public class DocumentUploadController {

    private final DocumentProcessingService processingService;
    private final VectorStoreService vectorStoreService;

    public DocumentUploadController(
            DocumentProcessingService processingService,
            VectorStoreService vectorStoreService) {

        this.processingService = processingService;
        this.vectorStoreService = vectorStoreService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadDocument(
            @RequestParam("file") MultipartFile file) throws IOException {

        // Step 1: Extract text and split into chunks
        List<Document> chunks = processingService.processFile(file);

        // Step 2: Store chunks and generate embeddings through VectorStore
        vectorStoreService.storeDocuments(chunks);

        // Step 3: Prepare response
        List<Map<String, Object>> results = chunks.stream()
                .map(chunk -> Map.<String, Object>of(
                        "text", chunk.getText(),
                        "metadata", chunk.getMetadata()))
                .toList();

        return Map.of(
                "success", true,
                "message", "Document processed and stored successfully",
                "totalChunks", chunks.size(),
                "chunks", results
        );
    }
}
