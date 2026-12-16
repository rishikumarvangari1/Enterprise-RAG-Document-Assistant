package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.collection.DocumentCollectionService;
import com.enterprise.embeddingvectordatabase.service.DocumentProcessingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.ai.vectorstore.pgvector.autoconfigure.PgVectorStoreAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@AutoConfigureTestRestTemplate
@SpringBootTest(
        classes = DocumentUploadMultipartLimitIntegrationTest.TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.servlet.multipart.enabled=true",
                "spring.servlet.multipart.max-file-size=10MB",
                "spring.servlet.multipart.max-request-size=11MB",
                "server.tomcat.max-swallow-size=11MB"
        }
)
class DocumentUploadMultipartLimitIntegrationTest {

    private static final int TEN_MB = 10 * 1024 * 1024;

    @Autowired
    private TestRestTemplate restTemplate;

    @MockitoBean
    private DocumentProcessingService processingService;

    @MockitoBean
    private VectorStoreService vectorStoreService;

    @MockitoBean
    private DocumentCollectionService collectionService;

    @BeforeEach
    void setUp() throws java.io.IOException {
        reset(processingService, vectorStoreService, collectionService);

        when(processingService.processFile(any(MultipartFile.class)))
                .thenReturn(List.of(new Document("Embedded HTTP upload test")));
    }

    @Test
    void shouldAcceptFileSmallerThanTenMegabytes() throws java.io.IOException {
        ResponseEntity<String> response = uploadTextFile(TEN_MB - 1);

        assertEquals(HttpStatus.OK, response.getStatusCode(),
                "A file below the configured limit should be accepted");

        verify(processingService).processFile(any(MultipartFile.class));
        verify(vectorStoreService).storeDocuments(anyList());
    }

    @Test
    void shouldAcceptFileExactlyTenMegabytes() throws java.io.IOException {
        ResponseEntity<String> response = uploadTextFile(TEN_MB);

        assertEquals(HttpStatus.OK, response.getStatusCode(),
                "A file exactly at the configured limit should be accepted");

        verify(processingService).processFile(any(MultipartFile.class));
        verify(vectorStoreService).storeDocuments(anyList());
    }

    @Test
    void shouldRejectFileOneByteAboveTenMegabytes() {
        ResponseEntity<String> response = uploadTextFile(TEN_MB + 1);

        assertEquals(413, response.getStatusCode().value(),
                "A file exceeding the configured limit must return HTTP 413");

        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("File size must not exceed 10 MB"),
                "The response should contain the configured upload-size error message");

        verifyNoInteractions(processingService, vectorStoreService);
    }

    private ResponseEntity<String> uploadTextFile(int fileSize) {
        byte[] content = new byte[fileSize];

        ByteArrayResource resource = new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return "embedded-http-limit-test.txt";
            }
        };

        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.TEXT_PLAIN);

        HttpEntity<ByteArrayResource> filePart =
                new HttpEntity<>(resource, fileHeaders);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", filePart);

        HttpHeaders requestHeaders = new HttpHeaders();
        requestHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);

        HttpEntity<MultiValueMap<String, Object>> request =
                new HttpEntity<>(body, requestHeaders);

        return restTemplate.postForEntity(
                "/api/documents/upload",
                request,
                String.class
        );
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            FlywayAutoConfiguration.class,
            SecurityAutoConfiguration.class,
            ServletWebSecurityAutoConfiguration.class,
            PgVectorStoreAutoConfiguration.class
    })
    @Import({
            DocumentUploadController.class,
            GlobalExceptionHandler.class
    })
    static class TestApplication {
    }
}
