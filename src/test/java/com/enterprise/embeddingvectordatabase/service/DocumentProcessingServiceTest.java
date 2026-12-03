package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DocumentProcessingServiceTest {

    private final DocumentProcessingService service = new DocumentProcessingService();

    @Test
    void shouldSanitizePathTraversalInFilename() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "../../etc/sample.txt",
                "text/plain",
                "Enterprise RAG test content.".getBytes(StandardCharsets.UTF_8)
        );

        List<Document> chunks = service.processFile(file);

        assertFalse(chunks.isEmpty());
        assertEquals("sample.txt", chunks.get(0).getMetadata().get("source"));
    }

    @Test
    void shouldRejectUnsupportedFileExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "malware.exe",
                "application/octet-stream",
                "binary".getBytes(StandardCharsets.UTF_8)
        );

        assertThrows(IllegalArgumentException.class, () -> service.processFile(file));
    }

    @Test
    void shouldRejectEmptyFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "empty.txt",
                "text/plain",
                new byte[0]
        );

        assertThrows(IllegalArgumentException.class, () -> service.processFile(file));
    }
}
