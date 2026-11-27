
package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.service.EmbeddingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.ai.document.Document;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.http.MediaType.APPLICATION_JSON;

@ExtendWith(MockitoExtension.class)
class EmbeddingControllerTest {

    @Mock
    private EmbeddingService embeddingService;

    @Mock
    private VectorStoreService vectorStoreService;

    @InjectMocks
    private EmbeddingController embeddingController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(embeddingController)
                .build();
    }

    @Test
    void shouldGenerateEmbeddingSuccessfully() throws Exception {

        when(embeddingService.generateEmbedding("test document"))
                .thenReturn(new float[]{0.1f, 0.2f, 0.3f});

        mockMvc.perform(post("/api/embeddings/generate")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "text": "test document"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.dimensions").value(3));

        verify(embeddingService).generateEmbedding("test document");
    }

    @Test
    void shouldStoreDocumentSuccessfully() throws Exception {

        mockMvc.perform(post("/api/embeddings/store")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "text": "Spring AI with pgvector",
                                    "source": "junit-test"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("Document stored successfully"));

        verify(vectorStoreService).storeText(
                eq("Spring AI with pgvector"),
                eq(Map.of("source", "junit-test"))
        );
    }

    @Test
    void shouldSearchSimilarDocumentsSuccessfully() throws Exception {

        Document document = new Document(
                "Spring AI supports semantic search.",
                Map.of("source", "junit-test")
        );

        when(vectorStoreService.searchSimilarText(
                "semantic search",
                5
        )).thenReturn(List.of(document));

        mockMvc.perform(post("/api/embeddings/search")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "query": "semantic search",
                                    "topK": 5
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].text")
                        .value("Spring AI supports semantic search."))
                .andExpect(jsonPath("$[0].metadata.source")
                        .value("junit-test"));

        verify(vectorStoreService).searchSimilarText(
                "semantic search",
                5
        );
    }
}
