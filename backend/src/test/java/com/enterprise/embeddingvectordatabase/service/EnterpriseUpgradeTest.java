package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.auth.PasswordResetService;
import com.enterprise.embeddingvectordatabase.auth.UserRepository;
import com.enterprise.embeddingvectordatabase.collection.DocumentCollection;
import com.enterprise.embeddingvectordatabase.collection.DocumentCollectionService;
import com.enterprise.embeddingvectordatabase.rag.RagResponse;
import com.enterprise.embeddingvectordatabase.repository.PasswordResetTokenRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class EnterpriseUpgradeTest {

    @Test
    void shouldProcessMarkdownCsvJsonAndHtmlFiles() throws IOException {
        DocumentProcessingService service = new DocumentProcessingService();

        MockMultipartFile md = new MockMultipartFile(
                "file", "guide.md", "text/markdown",
                "# Enterprise RAG\n\nVector search guide.".getBytes(StandardCharsets.UTF_8));
        List<Document> mdChunks = service.processFile(md);
        assertFalse(mdChunks.isEmpty());
        assertEquals("markdown", mdChunks.get(0).getMetadata().get("document_type"));

        MockMultipartFile csv = new MockMultipartFile(
                "file", "metrics.csv", "text/csv",
                "name,score\nalpha,0.95\nbeta,0.88".getBytes(StandardCharsets.UTF_8));
        List<Document> csvChunks = service.processFile(csv);
        assertFalse(csvChunks.isEmpty());
        assertEquals("csv", csvChunks.get(0).getMetadata().get("document_type"));

        MockMultipartFile json = new MockMultipartFile(
                "file", "config.json", "application/json",
                "{\"engine\":\"pgvector\",\"dims\":768}".getBytes(StandardCharsets.UTF_8));
        List<Document> jsonChunks = service.processFile(json);
        assertFalse(jsonChunks.isEmpty());
        assertEquals("json", jsonChunks.get(0).getMetadata().get("document_type"));

        MockMultipartFile html = new MockMultipartFile(
                "file", "page.html", "text/html",
                "<html><head><style>body{color:red}</style><script>alert(1)</script></head><body><h1>Title</h1><p>Hello &amp; welcome&nbsp;world.</p></body></html>"
                        .getBytes(StandardCharsets.UTF_8));
        List<Document> htmlChunks = service.processFile(html);
        assertFalse(htmlChunks.isEmpty());
        assertEquals("html", htmlChunks.get(0).getMetadata().get("document_type"));
        assertTrue(htmlChunks.get(0).getText().contains("Hello & welcome world."));
        assertFalse(htmlChunks.get(0).getText().contains("alert(1)"));
    }

    @Test
    void shouldRejectInvalidJsonFile() {
        DocumentProcessingService service = new DocumentProcessingService();
        MockMultipartFile invalidJson = new MockMultipartFile(
                "file", "broken.json", "application/json",
                "{invalid json".getBytes(StandardCharsets.UTF_8));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> service.processFile(invalidJson));
        assertTrue(ex.getMessage().contains("JSON"));
    }

    @Test
    void shouldReportAndClearEmbeddingCache() {
        EmbeddingModel model = mock(EmbeddingModel.class);
        float[] vec = new float[768];
        vec[0] = 1.0f;
        when(model.embed(anyString())).thenReturn(vec);

        EmbeddingService service = new EmbeddingService(model);
        service.generateEmbedding("hello world");

        Map<String, Object> infoBefore = service.getEmbeddingInfo();
        assertEquals("ollama", infoBefore.get("provider"));
        assertEquals(768, infoBefore.get("expectedDimensions"));
        assertEquals(1, infoBefore.get("cacheSize"));
        assertTrue((Boolean) infoBefore.get("cacheEnabled"));

        int evicted = service.clearCache();
        assertEquals(1, evicted);
        assertEquals(0, service.getEmbeddingInfo().get("cacheSize"));
    }

    @Test
    void shouldIncludeCitationLabelsInRagPrompt() {
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ChatModel chatModel = mock(ChatModel.class);
        DocumentCollectionService collectionService = mock(DocumentCollectionService.class);

        when(vectorStoreService.searchSimilarText(anyString(), anyInt(), anyDouble()))
                .thenReturn(List.of(new Document("doc-1", "PostgreSQL uses pgvector.", Map.of("source", "db.txt"))));
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("It uses pgvector [S1].")))));

        RagService ragService = new RagService(vectorStoreService, chatModel, collectionService);
        RagResponse response = ragService.askQuestion("What does PostgreSQL use?", 3, 0.0);

        ArgumentCaptor<Prompt> promptCaptor = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(promptCaptor.capture());
        assertTrue(promptCaptor.getValue().getContents().contains("Available citation labels: [S1]"));
        assertEquals("VALID", response.citationIntegrity().status());
    }

    @Test
    void shouldSupportSixArgRagServiceConstructorAndDocumentCollectionSetters() {
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ChatModel chatModel = mock(ChatModel.class);
        DocumentCollectionService collectionService = mock(DocumentCollectionService.class);
        RerankingService rerankingService = mock(RerankingService.class);
        MmrRetrievalService mmrRetrievalService = mock(MmrRetrievalService.class);
        SemanticDuplicateFilteringService dedupService = mock(SemanticDuplicateFilteringService.class);

        RagService ragService = new RagService(
                vectorStoreService,
                chatModel,
                collectionService,
                rerankingService,
                mmrRetrievalService,
                dedupService);
        assertNotNull(ragService);

        Instant now = Instant.now();
        DocumentCollection collection = new DocumentCollection();
        collection.setId(42L);
        collection.setName("Engineering");
        collection.setDescription("Docs");
        collection.setCreatedAt(now);

        assertEquals(42L, collection.getId());
        assertEquals("Engineering", collection.getName());
        assertEquals("Docs", collection.getDescription());
        assertEquals(now, collection.getCreatedAt());
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldConstructPasswordResetServiceWithObjectProvider() {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);

        PasswordResetService service = new PasswordResetService(
                mock(UserRepository.class),
                mock(PasswordResetTokenRepository.class),
                mock(PasswordEncoder.class),
                provider,
                mock(JdbcTemplate.class),
                "http://localhost:3000/",
                "noreply@example.com");
        assertNotNull(service);

        PasswordResetService nullProviderService = new PasswordResetService(
                mock(UserRepository.class),
                mock(PasswordResetTokenRepository.class),
                mock(PasswordEncoder.class),
                (ObjectProvider<JavaMailSender>) null,
                mock(JdbcTemplate.class),
                "http://localhost:3000",
                "");
        assertNotNull(nullProviderService);
    }
}
