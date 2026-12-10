package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.collection.DocumentCollection;
import com.enterprise.embeddingvectordatabase.collection.DocumentCollectionService;
import com.enterprise.embeddingvectordatabase.service.DocumentProcessingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Future;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.CountDownLatch;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class DocumentUploadControllerTest {

    @Mock
    private DocumentProcessingService processingService;

    @Mock
    private VectorStoreService vectorStoreService;

    @Mock
    private DocumentCollectionService collectionService;
    private DocumentUploadController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        controller = new DocumentUploadController(
                processingService,
                vectorStoreService,
                collectionService,
                2
        );

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldUploadAndStoreTxtDocumentSuccessfully() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "sample.txt", "text/plain",
                "Enterprise RAG upload test".getBytes()
        );

        List<Document> chunks = List.of(
                new Document("Enterprise RAG upload test",
                        Map.of("source", "sample.txt"))
        );

        when(processingService.processFile(any())).thenReturn(chunks);

        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.totalChunks").value(1))
                .andExpect(jsonPath("$.chunks").doesNotExist())
                .andExpect(jsonPath("$.message")
                        .value("Document processed and stored successfully"));

        verify(processingService).processFile(any());
        verify(vectorStoreService).storeDocuments(chunks);
        verifyNoInteractions(collectionService);
    }

    @Test
    void shouldUploadDocumentIntoExistingCollection() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "collection.txt", "text/plain",
                "Collection upload test".getBytes()
        );

        List<Document> chunks = List.of(
                new Document("Collection upload test",
                        Map.of("source", "collection.txt"))
        );

        when(collectionService.findById(7L))
                .thenReturn(new DocumentCollection(
                        7L, "Engineering", "Engineering documents", null));
        when(processingService.processFile(any())).thenReturn(chunks);

        mockMvc.perform(multipart("/api/documents/upload")
                        .file(file)
                        .param("collectionId", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.collectionId").value(7))
                .andExpect(jsonPath("$.totalChunks").value(1));

        verify(collectionService).findById(7L);
        verify(processingService).processFile(any());
        verify(vectorStoreService).storeDocuments(chunks, 7L);
    }

    @Test
    void shouldRejectUnsupportedFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "malware.exe", "application/octet-stream",
                "invalid".getBytes()
        );

        when(processingService.processFile(any()))
                .thenThrow(new IllegalArgumentException(
                        "Only PDF and TXT files are supported"));

        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        verifyNoInteractions(vectorStoreService);
    }

    @Test
    void shouldRejectEmptyFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "empty.txt", "text/plain", new byte[0]
        );

        when(processingService.processFile(any()))
                .thenThrow(new IllegalArgumentException(
                        "Please upload a non-empty file"));

        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        verifyNoInteractions(vectorStoreService);
    }

    @Test
    void shouldRejectMissingFilePart() throws Exception {
        mockMvc.perform(multipart("/api/documents/upload"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        verifyNoInteractions(processingService);
        verifyNoInteractions(vectorStoreService);
    }

    @Test
    void shouldRejectNonexistentCollectionBeforeProcessing() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "sample.txt", "text/plain",
                "Collection validation test".getBytes()
        );

        when(collectionService.findById(999L))
                .thenThrow(new IllegalArgumentException(
                        "Collection not found: 999"));

        mockMvc.perform(multipart("/api/documents/upload")
                        .file(file)
                        .param("collectionId", "999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        verify(collectionService).findById(999L);
        verifyNoInteractions(processingService);
        verifyNoInteractions(vectorStoreService);
    }

    @Test
    void shouldNotStoreDocumentsWhenProcessingFails() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "broken.txt", "text/plain",
                "test".getBytes()
        );

        when(processingService.processFile(any()))
                .thenThrow(new IllegalArgumentException(
                        "No readable text found"));

        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isBadRequest());

        verify(processingService).processFile(any());
        verifyNoInteractions(vectorStoreService);
    }

    @Test
    void shouldReturnServerErrorWhenVectorStorageFails() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "sample.txt", "text/plain",
                "Storage failure test".getBytes()
        );

        List<Document> chunks = List.of(
                new Document("Storage failure test")
        );

        when(processingService.processFile(any())).thenReturn(chunks);
        doThrow(new RuntimeException("Storage failure"))
                .when(vectorStoreService).storeDocuments(chunks);

        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void shouldRunRealTxtProcessingThroughUploadEndpoint() throws Exception {
        DocumentUploadController realController = new DocumentUploadController(
                new DocumentProcessingService(),
                vectorStoreService,
                collectionService
        );

        MockMvc realMockMvc = MockMvcBuilders.standaloneSetup(realController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        String content = "Enterprise RAG real upload integration test. "
                + "This text must be extracted by the actual document processing "
                + "service and passed to the vector storage service.";

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "real-upload.txt",
                "text/plain",
                content.getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );

        realMockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.totalChunks").isNumber())
                .andExpect(jsonPath("$.chunks").doesNotExist());

        verify(vectorStoreService).storeDocuments(argThat(chunks ->
                chunks != null
                        && !chunks.isEmpty()
                        && chunks.stream().anyMatch(chunk ->
                                chunk.getText().contains(
                                        "Enterprise RAG real upload integration test"))
        ));

        verifyNoInteractions(collectionService);
    }

    @Test
    void shouldRejectConcurrentUploadWhenCapacityIsFull() throws Exception {
        controller = new DocumentUploadController(processingService, vectorStoreService, collectionService, 1);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        MockMultipartFile file = new MockMultipartFile("file", "concurrent.txt", "text/plain", "concurrent".getBytes());
        List<Document> chunks = List.of(new Document("concurrent"));
        doAnswer(invocation -> {
            started.countDown();
            if (!release.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Test processing timed out");
            return chunks;
        }).when(processingService).processFile(any());
        try {
            Future<Map<String, Object>> first = executor.submit(() -> controller.uploadDocument(file, null));
            assertTrue(started.await(5, TimeUnit.SECONDS));
            org.springframework.web.server.ResponseStatusException exception = assertThrows(
                    org.springframework.web.server.ResponseStatusException.class,
                    () -> controller.uploadDocument(file, null));
            assertEquals(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
            release.countDown();
            assertTrue(first.get(5, TimeUnit.SECONDS).containsKey("success"));
            verify(processingService, times(1)).processFile(any());
            verify(vectorStoreService, times(1)).storeDocuments(chunks);
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void shouldReleaseUploadPermitWhenProcessingFails() throws Exception {
        controller = new DocumentUploadController(processingService, vectorStoreService, collectionService, 1);
        MockMultipartFile file = new MockMultipartFile("file", "retry.txt", "text/plain", "retry".getBytes());
        List<Document> chunks = List.of(new Document("retry"));
        when(processingService.processFile(any()))
                .thenThrow(new IllegalStateException("Simulated processing failure"))
                .thenReturn(chunks);
        assertThrows(IllegalStateException.class, () -> controller.uploadDocument(file, null));
        Map<String, Object> response = controller.uploadDocument(file, null);
        assertEquals(true, response.get("success"));
        verify(processingService, times(2)).processFile(any());
        verify(vectorStoreService).storeDocuments(chunks);
    }}