package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.collection.DocumentCollectionService;
import com.enterprise.embeddingvectordatabase.config.SecurityConfig;
import com.enterprise.embeddingvectordatabase.service.DocumentProcessingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = DocumentUploadController.class)
@ContextConfiguration(classes = DocumentUploadController.class)
@Import(SecurityConfig.class)
class DocumentUploadSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentProcessingService processingService;

    @MockitoBean
    private VectorStoreService vectorStoreService;

    @MockitoBean
    private DocumentCollectionService collectionService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void shouldRejectUnauthenticatedUploadBeforeCallingServices() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "security-test.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "Unauthenticated upload test".getBytes()
        );

        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(
                processingService,
                vectorStoreService,
                collectionService
        );
    }

    @Test
    void shouldAllowAuthenticatedUserToUploadThroughRealController() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "authenticated-test.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "Authenticated upload test".getBytes()
        );

        List<Document> chunks = List.of(
                new Document("Authenticated upload test")
        );

        when(processingService.processFile(any())).thenReturn(chunks);

        mockMvc.perform(multipart("/api/documents/upload")
                        .file(file)
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.totalChunks").value(1))
                .andExpect(jsonPath("$.chunks").doesNotExist());

        verify(processingService).processFile(any());
        verify(vectorStoreService).storeDocuments(chunks);
        verifyNoInteractions(collectionService);
    }
}
