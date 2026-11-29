
package com.enterprise.embeddingvectordatabase.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocumentProcessingService {

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;

    private final TokenTextSplitter textSplitter =
            new TokenTextSplitter();

    public List<Document> processFile(MultipartFile file)
            throws IOException {

        // 1. Validate file
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please upload a non-empty file");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "File size must not exceed 10 MB");
        }

        String filename = file.getOriginalFilename();

        if (filename == null || filename.isBlank()) {
            throw new IllegalArgumentException(
                    "File name is required");
        }

        String lowerName = filename.toLowerCase(Locale.ROOT);

        // 2. Read file bytes
        byte[] bytes = file.getBytes();

        List<Document> documents;

        // 3. Extract PDF text
        if (lowerName.endsWith(".pdf")) {

            ByteArrayResource resource =
                    new ByteArrayResource(bytes) {
                        @Override
                        public String getFilename() {
                            return filename;
                        }
                    };

            PagePdfDocumentReader pdfReader =
                    new PagePdfDocumentReader(resource);

            documents = pdfReader.read();

        }

        // 4. Extract TXT text
        else if (lowerName.endsWith(".txt")) {

            String text = new String(
                    bytes, StandardCharsets.UTF_8);

            if (text.isBlank()) {
                throw new IllegalArgumentException(
                        "The uploaded file contains no text");
            }

            Document document = new Document(
                    text,
                    Map.of("source", filename));

            documents = List.of(document);

        }

        // 5. Reject unsupported files
        else {
            throw new IllegalArgumentException(
                    "Only PDF and TXT files are supported");
        }

        // 6. Check extracted content
        if (documents.isEmpty()) {
            throw new IllegalArgumentException(
                    "No text could be extracted from the file");
        }

        boolean hasText = documents.stream()
                .anyMatch(doc ->
                        doc.getText() != null &&
                        !doc.getText().isBlank());

        if (!hasText) {
            throw new IllegalArgumentException(
                    "No readable text found in the document");
        }

        // 7. Split documents into chunks
        return textSplitter.apply(documents);
    }
}
