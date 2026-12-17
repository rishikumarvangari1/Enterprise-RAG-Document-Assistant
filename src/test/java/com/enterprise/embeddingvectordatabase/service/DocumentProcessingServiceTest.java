
package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import static org.junit.jupiter.api.Assertions.*;

class DocumentProcessingServiceTest {

    private final DocumentProcessingService processingService =
            new DocumentProcessingService();

    // Test 1: Reject empty file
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

    // Test 2: Reject unsupported file type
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

    // Test 3: Reject files larger than 10 MB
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

    // Test 4: Reject blank text file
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

    // Test 5: Process valid text file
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

    // Test 6: Process valid PDF file
    @Test
    void shouldProcessValidPdfFile() throws Exception {

        byte[] pdfBytes = createSamplePdf();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "sample.pdf",
                "application/pdf",
                pdfBytes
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

    // Test 7: Reject invalid PDF file
    @Test
    void shouldRejectInvalidPdfFile() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "invalid.pdf",
                "application/pdf",
                "This is not a valid PDF".getBytes()
        );

        assertThrows(
                Exception.class,
                () -> processingService.processFile(file)
        );
    }

    // Test 8: Reject file with missing filename
    @Test
    void shouldRejectFileWithMissingFilename() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                null,
                "text/plain",
                "Sample document content".getBytes()
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> processingService.processFile(file)
        );

        assertEquals("File name is required", exception.getMessage());
    }

    // Test 9: Process TXT file with uppercase extension
    @Test
    void shouldProcessUppercaseTxtExtension() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "SAMPLE.TXT",
                "text/plain",
                "This is a valid uppercase TXT file.".getBytes()
        );

        List<Document> documents =
                processingService.processFile(file);

        assertNotNull(documents);
        assertFalse(documents.isEmpty());
    }

    // Test 10: Process PDF file with uppercase extension
    @Test
    void shouldProcessUppercasePdfExtension() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "SAMPLE.PDF",
                "application/pdf",
                createSamplePdf()
        );

        List<Document> documents =
                processingService.processFile(file);

        assertNotNull(documents);
        assertFalse(documents.isEmpty());
    }

    // Test 11: Reject PDF containing no readable text
    @Test
    void shouldRejectPdfWithoutReadableText() throws Exception {

        byte[] pdfBytes;

        try (PDDocument pdfDocument = new PDDocument();
             ByteArrayOutputStream outputStream =
                     new ByteArrayOutputStream()) {

            pdfDocument.addPage(new PDPage());
            pdfDocument.save(outputStream);
            pdfBytes = outputStream.toByteArray();
        }

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "blank.pdf",
                "application/pdf",
                pdfBytes
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> processingService.processFile(file)
        );
    }


    // Helper method to create a sample PDF
    private byte[] createSamplePdf() throws Exception {

        try (PDDocument pdfDocument = new PDDocument();
             ByteArrayOutputStream outputStream =
                     new ByteArrayOutputStream()) {

            PDPage page = new PDPage();
            pdfDocument.addPage(page);

            try (PDPageContentStream contentStream =
                         new PDPageContentStream(pdfDocument, page)) {

                contentStream.beginText();

                contentStream.setFont(
                        new PDType1Font(
                                Standard14Fonts.FontName.HELVETICA
                        ),
                        12
                );

                contentStream.newLineAtOffset(50, 700);

                contentStream.showText(
                        "Spring AI makes document processing easier."
                );

                contentStream.endText();
            }

            pdfDocument.save(outputStream);

            return outputStream.toByteArray();
        }
    }
}
