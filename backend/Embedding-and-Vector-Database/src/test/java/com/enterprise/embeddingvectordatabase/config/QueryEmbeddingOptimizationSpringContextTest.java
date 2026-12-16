package com.enterprise.embeddingvectordatabase.config;

import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class QueryEmbeddingOptimizationSpringContextTest {

    @Test
    void shouldRegisterOptimizedEmbeddingModelInSpringContext() {

        EmbeddingModel delegate = mock(EmbeddingModel.class);

        doReturn(new float[]{1.0f, 2.0f})
                .when(delegate).embed("spring context query");

        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext()) {

            context.getEnvironment().getPropertySources().addFirst(
                    new MapPropertySource(
                            "queryEmbeddingTestProperties",
                            Map.of(
                                    "app.retrieval.query-embedding-cache.enabled", "true",
                                    "app.retrieval.query-embedding-cache.max-size", "10",
                                    "app.embedding.provider", "ollama",
                                    "app.embedding.default-model", "nomic-embed-text",
                                    "app.embedding.model-version", "1",
                                    "spring.ai.vectorstore.pgvector.dimensions", "768"
                            )
                    )
            );

            context.registerBean(
                    "ollamaEmbeddingModel",
                    EmbeddingModel.class,
                    () -> delegate
            );

            context.addBeanFactoryPostProcessor(
                    new org.springframework.context.support.PropertySourcesPlaceholderConfigurer()
            );

            context.registerBean(QueryEmbeddingOptimizationPostProcessor.class);

            context.refresh();

            EmbeddingModel optimized =
                    context.getBean("ollamaEmbeddingModel", EmbeddingModel.class);

            assertNotSame(delegate, optimized);

            assertArrayEquals(
                    new float[]{1.0f, 2.0f},
                    optimized.embed("spring context query")
            );

            assertArrayEquals(
                    new float[]{1.0f, 2.0f},
                    optimized.embed("spring context query")
            );

            verify(delegate, times(1)).embed("spring context query");
        }
    }
}