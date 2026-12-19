package com.enterprise.embeddingvectordatabase.controller;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.enterprise.embeddingvectordatabase.collection.DocumentCollectionService;
import com.enterprise.embeddingvectordatabase.service.DocumentProcessingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;

import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documents")
public class DocumentUploadController {

    private final DocumentProcessingService processingService;
    private final VectorStoreService vectorStoreService;
    private final DocumentCollectionService collectionService;
    private final Semaphore uploadSlots;
public DocumentUploadController(
            DocumentProcessingService processingService,
            VectorStoreService vectorStoreService,
            DocumentCollectionService collectionService) {

        this(processingService, vectorStoreService, collectionService, 2);
    }

    @Autowired
    public DocumentUploadController(
            DocumentProcessingService processingService,
            VectorStoreService vectorStoreService,
            DocumentCollectionService collectionService,
            @Value("${app.document-processing.max-concurrent-uploads:2}") int maxConcurrentUploads) {

        if (maxConcurrentUploads < 1) {
            throw new IllegalArgumentException("Maximum concurrent uploads must be at least 1");
        }

        this.processingService = processingService;
        this.vectorStoreService = vectorStoreService;
        this.collectionService = collectionService;
        this.uploadSlots = new Semaphore(maxConcurrentUploads);
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "collectionId", required = false) Long collectionId)
            throws IOException {

        if (!uploadSlots.tryAcquire()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Document upload capacity is currently full. Please retry shortly."
            );
        }

        try {
            if (collectionId != null) {
                collectionService.findById(collectionId);
            }

            List<Document> chunks = processingService.processFile(file);

            if (collectionId == null) {
                vectorStoreService.storeDocuments(chunks);
            } else {
                vectorStoreService.storeDocuments(chunks, collectionId);
            }

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("message", "Document processed and stored successfully");
            response.put("totalChunks", chunks.size());

            if (collectionId != null) {
                response.put("collectionId", collectionId);
            }

            return response;
        } finally {
            uploadSlots.release();
        }
    }
}