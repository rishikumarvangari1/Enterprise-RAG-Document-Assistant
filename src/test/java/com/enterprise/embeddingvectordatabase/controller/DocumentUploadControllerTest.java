
package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.service.DocumentProcessingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DocumentUploadControllerTest {

    private DocumentProcessingService processingService;
    private VectorStoreService vectorStoreService;
    private DocumentUploadController controller;

    @BeforeEach
    void setUp() {
        processingService = mock(DocumentProcessingService.class);
        vectorStoreService = mock(VectorStoreService.class);

        controller = new DocumentUploadController(
                processingService,
                vectorStoreService
        );
    }

    @Test
    void shouldUploadDocumentSuccessfully() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "sample.txt",
                "text/plain",
                "Spring AI document processing".getBytes()
        );

        List<Document> chunks = List.of(
                new Document(
                        "Spring AI document processing",
                        Map.of("source", "sample.txt")
                )
        );

        when(processingService.processFile(file))
                .thenReturn(chunks);

        Map<String, Object> response =
                controller.uploadDocument(file);

        assertTrue((Boolean) response.get("success"));
        assertEquals(
                "Document processed and stored successfully",
                response.get("message")
        );
        assertEquals(1, response.get("totalChunks"));
        assertNotNull(response.get("chunks"));

        verify(processingService).processFile(file);
        verify(vectorStoreService).storeDocuments(chunks);
    }

    @Test
    void shouldStoreMultipleDocumentChunks() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "sample.txt",
                "text/plain",
                "Sample document content".getBytes()
        );

        List<Document> chunks = List.of(
                new Document("First chunk", Map.of("source", "sample.txt")),
                new Document("Second chunk", Map.of("source", "sample.txt"))
        );

        when(processingService.processFile(file))
                .thenReturn(chunks);

        Map<String, Object> response =
                controller.uploadDocument(file);

        assertEquals(2, response.get("totalChunks"));

        verify(vectorStoreService).storeDocuments(chunks);
    }

    @Test
    void shouldNotStoreDocumentWhenProcessingFails() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "invalid.txt",
                "text/plain",
                "Invalid content".getBytes()
        );

        when(processingService.processFile(file))
                .thenThrow(new IllegalArgumentException(
                        "Unsupported document"
                ));

        assertThrows(
                IllegalArgumentException.class,
                () -> controller.uploadDocument(file)
        );

        verify(processingService).processFile(file);
        verifyNoInteractions(vectorStoreService);
    }
}
