package com.enterprise.embeddingvectordatabase.service;

import java.io.IOException;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocumentProcessingService {

    private static final long MAX_FILE_SIZE = 10L * 1024L * 1024L;
    private static final int PDF_SIGNATURE_SCAN_LIMIT = 1024;
    private static final int MAX_PDF_PAGES = 100;
    private static final int MAX_EXTRACTED_TEXT_CHARS = 2_000_000;
    private static final int MAX_GENERATED_CHUNKS = 5_000;
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Value("${app.document-processing.chunk-size:800}")
    private int chunkSize = 800;

    public List<Document> processFile(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please upload a non-empty file");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("File size must not exceed 10 MB");
        }

        String rawFilename = file.getOriginalFilename();
        if (rawFilename == null || rawFilename.isBlank()) {
            throw new IllegalArgumentException("File name is required");
        }

        String filename = sanitizeFilename(rawFilename);
        String lowerName = filename.toLowerCase(Locale.ROOT);
        String contentType = file.getContentType();
        byte[] bytes = file.getBytes();

        List<Document> documents;

        if (lowerName.endsWith(".pdf")) {
            validateContentType(contentType, "application/pdf");
            validatePdfSignature(bytes);
            documents = extractPdfDocuments(bytes, filename);
        } else if (lowerName.endsWith(".txt")) {
            validateContentType(contentType, "text/plain");
            documents = List.of(createTextDocument(decodeUtf8Text(bytes), filename, "text"));
        } else if (lowerName.endsWith(".md") || lowerName.endsWith(".markdown")) {
            validateContentTypes(contentType, "text/markdown", "text/plain", "text/x-markdown");
            documents = List.of(createTextDocument(decodeUtf8Text(bytes), filename, "markdown"));
        } else if (lowerName.endsWith(".csv")) {
            validateContentTypes(contentType, "text/csv", "application/csv", "text/plain");
            documents = List.of(createTextDocument(decodeUtf8Text(bytes), filename, "csv"));
        } else if (lowerName.endsWith(".json")) {
            validateContentTypes(contentType, "application/json", "text/json", "text/plain");
            String rawJson = decodeUtf8Text(bytes);
            try {
                OBJECT_MAPPER.readTree(rawJson);
            } catch (Exception exception) {
                throw new IllegalArgumentException("The uploaded JSON file is invalid");
            }
            documents = List.of(createTextDocument(rawJson, filename, "json"));
        } else if (lowerName.endsWith(".html") || lowerName.endsWith(".htm")) {
            validateContentTypes(contentType, "text/html", "application/xhtml+xml", "text/plain");
            String cleanedHtml = stripHtml(decodeUtf8Text(bytes));
            documents = List.of(createTextDocument(cleanedHtml, filename, "html"));
        } else {
            throw new IllegalArgumentException(
                    "Supported file types: PDF, TXT, MD, CSV, JSON, and HTML");
        }

        if (documents.isEmpty()) {
            throw new IllegalArgumentException(
                    "No readable text found in the document");
        }

        List<Document> allChunks = new ArrayList<>();
        int effectiveChunkSize = chunkSize > 0 ? chunkSize : 800;

        for (Document document : documents) {
            if (document.getText() == null || document.getText().isBlank()) {
                continue;
            }

            int remaining = MAX_GENERATED_CHUNKS - allChunks.size();

            // Generate at most one extra chunk to detect limit overflow.
            int allowedForThisDocument = Math.min(
                    remaining + 1, MAX_GENERATED_CHUNKS);

            TokenTextSplitter splitter = TokenTextSplitter.builder()
                    .withChunkSize(effectiveChunkSize)
                    .withMaxNumChunks(allowedForThisDocument)
                    .build();

            List<Document> chunks = splitter.apply(List.of(document));

            if (chunks == null || chunks.isEmpty()) {
                continue;
            }

            if (chunks.size() > remaining) {
                throw new IllegalArgumentException(
                        "The document generates too many text chunks");
            }

            allChunks.addAll(chunks);
        }

        if (allChunks.isEmpty()) {
            throw new IllegalArgumentException(
                    "No readable text chunks could be generated");
        }

        return allChunks;
    }

    private List<Document> extractPdfDocuments(byte[] bytes, String filename) {
        try (PDDocument pdf = Loader.loadPDF(bytes)) {
            int pageCount = pdf.getNumberOfPages();

            if (pageCount > MAX_PDF_PAGES) {
                throw new IllegalArgumentException(
                        "PDF documents must not exceed "
                                + MAX_PDF_PAGES + " pages");
            }

            List<Document> documents = new ArrayList<>();
            int totalExtractedCharacters = 0;

            for (int pageNumber = 1; pageNumber <= pageCount; pageNumber++) {
                int remainingCharacters =
                        MAX_EXTRACTED_TEXT_CHARS - totalExtractedCharacters;

                BoundedTextWriter writer =
                        new BoundedTextWriter(remainingCharacters);

                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setStartPage(pageNumber);
                stripper.setEndPage(pageNumber);

                try {
                    stripper.writeText(pdf, writer);
                } catch (ExtractedTextLimitException exception) {
                    throw new IllegalArgumentException(
                            "Extracted document text exceeds the maximum allowed size");
                }

                String pageText = writer.getText();
                totalExtractedCharacters += pageText.length();

                if (!pageText.isBlank()) {
                    documents.add(new Document(pageText, Map.of(
                            "source", filename,
                            "file_name", filename,
                            "page_number", pageNumber)));
                }
            }

            if (documents.isEmpty()) {
                throw new IllegalArgumentException(
                        "No readable text found in the PDF");
            }

            return documents;
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            throw new IllegalArgumentException(
                    "The uploaded PDF is invalid or unreadable");
        }
    }

    private void validateExtractedTextLength(int length) {
        if (length > MAX_EXTRACTED_TEXT_CHARS) {
            throw new IllegalArgumentException(
                    "Extracted document text exceeds the maximum allowed size");
        }
    }

    private static final class BoundedTextWriter extends Writer {
        private final int maximumCharacters;
        private final StringBuilder text = new StringBuilder();

        private BoundedTextWriter(int maximumCharacters) {
            this.maximumCharacters = maximumCharacters;
        }

        @Override
        public void write(char[] buffer, int offset, int length)
                throws IOException {
            if (length < 0 || offset < 0
                    || offset > buffer.length - length) {
                throw new IndexOutOfBoundsException();
            }

            if ((long) text.length() + length > maximumCharacters) {
                throw new ExtractedTextLimitException();
            }

            text.append(buffer, offset, length);
        }

        @Override
        public void flush() {
            // No external resource to flush.
        }

        @Override
        public void close() {
            // No external resource to close.
        }

        private String getText() {
            return text.toString();
        }
    }

    private static final class ExtractedTextLimitException extends IOException {
        private static final long serialVersionUID = 1L;
    }

    private Document createTextDocument(String text, String filename, String documentType) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "The uploaded file contains no text");
        }
        validateExtractedTextLength(text.length());
        return new Document(text, Map.of(
                "source", filename,
                "file_name", filename,
                "document_type", documentType));
    }

    private void validateContentTypes(String contentType, String... expectedTypes) {
        if (contentType == null || contentType.isBlank()) {
            return;
        }
        String normalized = contentType.split(";")[0].trim()
                .toLowerCase(Locale.ROOT);
        if ("application/octet-stream".equals(normalized)) {
            return;
        }
        for (String expected : expectedTypes) {
            if (expected.equals(normalized)) {
                return;
            }
        }
        throw new IllegalArgumentException(
                "Uploaded file content type does not match its extension");
    }

    private String stripHtml(String html) {
        return html
                .replaceAll("(?is)<script[^>]*>.*?</script>", " ")
                .replaceAll("(?is)<style[^>]*>.*?</style>", " ")
                .replaceAll("(?s)<[^>]+>", " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private void validateContentType(String contentType, String expectedType) {
        validateContentTypes(contentType, expectedType);
    }

    private void validatePdfSignature(byte[] bytes) {
        int scanLimit = Math.min(bytes.length, PDF_SIGNATURE_SCAN_LIMIT);
        byte[] signature = "%PDF-".getBytes(StandardCharsets.US_ASCII);

        for (int offset = 0; offset <= scanLimit - signature.length; offset++) {
            boolean matches = true;

            for (int index = 0; index < signature.length; index++) {
                if (bytes[offset + index] != signature[index]) {
                    matches = false;
                    break;
                }
            }

            if (matches) {
                return;
            }
        }

        throw new IllegalArgumentException(
                "The uploaded file does not contain a valid PDF signature");
    }

    private String decodeUtf8Text(byte[] bytes) {
        for (byte value : bytes) {
            if (value == 0) {
                throw new IllegalArgumentException(
                        "Binary content is not accepted as a TXT document");
            }
        }

        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException exception) {
            throw new IllegalArgumentException(
                    "TXT files must contain valid UTF-8 text");
        }
    }

    private String sanitizeFilename(String rawFilename) {
        String normalized = rawFilename.replace('\\', '/');
        int lastSlash = normalized.lastIndexOf('/');
        String baseName = lastSlash >= 0
                ? normalized.substring(lastSlash + 1)
                : normalized;

        String cleaned = baseName.replaceAll("[\\p{Cntrl}]", "").trim();

        if (cleaned.isEmpty() || ".".equals(cleaned) || "..".equals(cleaned)) {
            throw new IllegalArgumentException("Invalid file name");
        }

        return cleaned;
    }
}