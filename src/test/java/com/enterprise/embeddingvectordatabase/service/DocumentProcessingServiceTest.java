
package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DocumentProcessingServiceTest {

    private final DocumentProcessingService processingService =
            new DocumentProcessingService();

    @Test
    void shouldRejectEmptyFile() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "empty.txt",
                "text/plain",
                new byte[0]
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> processingService.processFile(file)
        );
    }

    @Test
    void shouldRejectUnsupportedFileType() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "document.docx",
                "application/octet-stream",
                "Sample content".getBytes()
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> processingService.processFile(file)
        );
    }

    @Test
    void shouldRejectFileLargerThan10MB() {

        byte[] largeContent = new byte[10 * 1024 * 1024 + 1];

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "large.txt",
                "text/plain",
                largeContent
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> processingService.processFile(file)
        );
    }

    @Test
    void shouldRejectBlankTextFile() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "blank.txt",
                "text/plain",
                "   \n   ".getBytes()
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> processingService.processFile(file)
        );
    }

    @Test
    void shouldProcessValidTextFile() throws Exception {

        String content =
                "Spring AI helps developers build intelligent applications. "
                + "It supports document processing and semantic search.";

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "sample.txt",
                "text/plain",
                content.getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );

        List<Document> documents =
                processingService.processFile(file);

        assertNotNull(documents);
        assertFalse(documents.isEmpty());

        assertTrue(
                documents.stream().anyMatch(document ->
                        document.getText() != null
                        && !document.getText().isBlank()
                )
        );
    }
}
