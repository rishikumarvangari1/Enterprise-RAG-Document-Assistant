
package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.service.EmbeddingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;

import io.restassured.http.ContentType;
import io.restassured.module.mockmvc.RestAssuredMockMvc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

import static io.restassured.module.mockmvc.RestAssuredMockMvc.given;
import static org.hamcrest.Matchers.equalTo;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmbeddingControllerRestAssuredTest {

    @Mock
    private EmbeddingService embeddingService;

    @Mock
    private VectorStoreService vectorStoreService;

    @InjectMocks
    private EmbeddingController embeddingController;

    @BeforeEach
    void setUp() {
        RestAssuredMockMvc.standaloneSetup(embeddingController);
    }

    @AfterEach
    void tearDown() {
        RestAssuredMockMvc.reset();
    }

    @Test
    void shouldGenerateEmbeddingSuccessfully() {

        when(embeddingService.generateEmbedding("test document"))
                .thenReturn(new float[]{0.1f, 0.2f, 0.3f});

        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "text": "test document"
                        }
                        """)
        .when()
                .post("/api/embeddings/generate")
        .then()
                .statusCode(200)
                .body("success", equalTo(true))
                .body("dimensions", equalTo(3));

        verify(embeddingService)
                .generateEmbedding("test document");
    }

    @Test
    void shouldStoreDocumentSuccessfully() {

        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "text": "Spring AI with pgvector",
                            "source": "rest-assured-test"
                        }
                        """)
        .when()
                .post("/api/embeddings/store")
        .then()
                .statusCode(200)
                .body("success", equalTo(true))
                .body("message",
                        equalTo("Document stored successfully"));

        verify(vectorStoreService).storeText(
                eq("Spring AI with pgvector"),
                eq(Map.of("source", "rest-assured-test"))
        );
    }

    @Test
    void shouldSearchSimilarDocumentsSuccessfully() {

        Document document = new Document(
                "Spring AI supports semantic search.",
                Map.of("source", "rest-assured-test")
        );

        when(vectorStoreService.searchSimilarText(
                "semantic search",
                5
        )).thenReturn(List.of(document));

        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "query": "semantic search",
                            "topK": 5
                        }
                        """)
        .when()
                .post("/api/embeddings/search")
        .then()
                .statusCode(200)
                .body("[0].text",
                        equalTo("Spring AI supports semantic search."))
                .body("[0].metadata.source",
                        equalTo("rest-assured-test"));

        verify(vectorStoreService).searchSimilarText(
                "semantic search",
                5
        );
    }
}
