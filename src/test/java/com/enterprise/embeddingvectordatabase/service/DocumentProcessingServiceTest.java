package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.io.ByteArrayOutputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import static org.junit.jupiter.api.Assertions.*;

class DocumentProcessingServiceTest {

    private final DocumentProcessingService service =
            new DocumentProcessingService();

    @Test
    void shouldProcessValidUtf8TxtFile() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "sample.txt", "text/plain",
                "Enterprise RAG test content.".getBytes(StandardCharsets.UTF_8));

        List<Document> chunks = service.processFile(file);

        assertFalse(chunks.isEmpty());
        assertEquals("sample.txt", chunks.get(0).getMetadata().get("source"));
        assertTrue(chunks.stream().anyMatch(
                chunk -> chunk.getText().contains("Enterprise RAG")));
    }

    @Test
    void shouldSanitizePathTraversalInFilename() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "../../etc/sample.txt", "text/plain",
                "Enterprise RAG test content.".getBytes(StandardCharsets.UTF_8));

        List<Document> chunks = service.processFile(file);

        assertFalse(chunks.isEmpty());
        assertEquals("sample.txt", chunks.get(0).getMetadata().get("source"));
    }

    @Test
    void shouldRejectUnsupportedFileExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "malware.exe", "application/octet-stream",
                "binary".getBytes(StandardCharsets.UTF_8));

        assertThrows(IllegalArgumentException.class,
                () -> service.processFile(file));
    }

    @Test
    void shouldRejectEmptyFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "empty.txt", "text/plain", new byte[0]);

        assertThrows(IllegalArgumentException.class,
                () -> service.processFile(file));
    }

    @Test
    void shouldRejectPdfWithoutPdfSignature() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "fake.pdf", "application/pdf",
                "This is not a PDF file".getBytes(StandardCharsets.UTF_8));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.processFile(file));

        assertTrue(exception.getMessage().contains("PDF signature"));
    }

    @Test
    void shouldRejectMimeTypeMismatch() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "sample.txt", "image/png",
                "ordinary text".getBytes(StandardCharsets.UTF_8));

        assertThrows(IllegalArgumentException.class,
                () -> service.processFile(file));
    }

    @Test
    void shouldRejectInvalidUtf8() {
        byte[] invalidUtf8 = new byte[] {
                (byte) 0xC3, (byte) 0x28
        };

        MockMultipartFile file = new MockMultipartFile(
                "file", "invalid.txt", "text/plain", invalidUtf8);

        assertThrows(IllegalArgumentException.class,
                () -> service.processFile(file));
    }

    @Test
    void shouldRejectBinaryContentDisguisedAsTxt() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "binary.txt", "text/plain",
                new byte[] { 65, 66, 0, 67 });

        assertThrows(IllegalArgumentException.class,
                () -> service.processFile(file));
    }

    @Test
    void shouldRejectFileLargerThanTenMegabytes() {
        byte[] oversized = new byte[10 * 1024 * 1024 + 1];

        MockMultipartFile file = new MockMultipartFile(
                "file", "large.txt", "text/plain", oversized);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.processFile(file));

        assertTrue(exception.getMessage().contains("10 MB"));
    }

    @Test
    void shouldExtractTextFromRealPdf() throws Exception {
        byte[] pdfBytes;

        try (PDDocument pdf = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            PDPage page = new PDPage();
            pdf.addPage(page);

            try (PDPageContentStream content = new PDPageContentStream(pdf, page)) {
                content.beginText();
                content.setFont(
                        new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700);
                content.showText("Enterprise RAG real PDF extraction test");
                content.endText();
            }

            pdf.save(output);
            pdfBytes = output.toByteArray();
        }

        MockMultipartFile file = new MockMultipartFile(
                "file", "real-sample.pdf", "application/pdf", pdfBytes);

        List<Document> chunks = service.processFile(file);

        assertFalse(chunks.isEmpty());
        String extractedText = chunks.stream()
                .map(Document::getText)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.joining(" | "));

        System.out.println("PDF EXTRACTED CHUNK COUNT: " + chunks.size());
        System.out.println("PDF EXTRACTED TEXT: [" + extractedText + "]");

        String normalizedText = extractedText.replaceAll("\\s+", " ").trim();

        assertTrue(normalizedText.contains("Enterprise RAG real PDF extraction test"),
                () -> "Expected PDF text was not extracted. Actual text: [" + extractedText + "]");
    }

    @Test
    void shouldRejectMalformedPdfWithValidSignature() {
        byte[] malformedPdf = (
                "%PDF-1.7\nThis is not a structurally valid PDF document\n"
        ).getBytes(StandardCharsets.US_ASCII);

        MockMultipartFile file = new MockMultipartFile(
                "file", "malformed.pdf", "application/pdf", malformedPdf);

        assertThrows(IllegalArgumentException.class,
                () -> service.processFile(file));
    }
    @Test
    void shouldSplitLongTxtFileIntoMultipleChunks() throws IOException {
        String longText = java.util.stream.IntStream.range(0, 250)
                .mapToObj(index -> "Record " + index
                        + ": Enterprise retrieval augmented generation "
                        + "preserves document context and semantic search accuracy.")
                .collect(java.util.stream.Collectors.joining(" "));

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "multi-chunk-test.txt",
                "text/plain",
                longText.getBytes(StandardCharsets.UTF_8));

        List<Document> chunks = service.processFile(file);

        assertTrue(chunks.size() > 1,
                "A sufficiently long TXT document must produce multiple chunks.");

        assertTrue(chunks.stream().allMatch(
                chunk -> chunk.getText() != null && !chunk.getText().isBlank()),
                "Every generated chunk must contain readable text.");

        assertTrue(chunks.stream().allMatch(
                chunk -> "multi-chunk-test.txt".equals(
                        chunk.getMetadata().get("source"))),
                "Every generated chunk must preserve the source filename metadata.");

        String combinedText = chunks.stream()
                .map(Document::getText)
                .collect(java.util.stream.Collectors.joining(" "));

        assertTrue(combinedText.contains("Record 0"),
                "The first record should be represented in the generated chunks.");

        assertTrue(combinedText.contains("Record 249"),
                "The last record should be represented in the generated chunks.");

        System.out.println("MULTI-CHUNK TEST COUNT: " + chunks.size());
        System.out.println("MULTI-CHUNK METADATA: VERIFIED");
        System.out.println("MULTI-CHUNK CONTENT BOUNDARIES: VERIFIED");
    }}