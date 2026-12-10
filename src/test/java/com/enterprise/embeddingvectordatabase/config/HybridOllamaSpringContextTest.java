package com.enterprise.embeddingvectordatabase.config;

import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.model.ollama.autoconfigure.OllamaConnectionDetails;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.env.MapPropertySource;

import java.lang.reflect.Proxy;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HybridOllamaSpringContextTest {

    @Test
    void shouldCreateLocalEmbeddingBeanAndPreserveCloudConnection() {

        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext()) {

            context.getEnvironment()
                    .getPropertySources()
                    .addFirst(new MapPropertySource(
                            "hybrid-test-properties",
                            Map.of(
                                    "app.ollama.embedding-base-url", "http://localhost:11434",
                                    "app.embedding.default-model", "nomic-embed-text:latest",
                                    "app.embedding.provider", "ollama",
                                    "app.embedding.model-version", "1",
                                    "app.retrieval.query-embedding-cache.enabled", "true",
                                    "app.retrieval.query-embedding-cache.max-size", "100",
                                    "spring.ai.vectorstore.pgvector.dimensions", "768",
                                    "spring.ai.ollama.base-url", "https://ollama.com/api",
                                    "app.ollama.api-key", ""
                            )
                    ));

            context.addBeanFactoryPostProcessor(
                    new PropertySourcesPlaceholderConfigurer()
            );

            context.register(
                    LocalOllamaEmbeddingConfig.class,
                    OllamaConfig.class,
                    QueryEmbeddingOptimizationPostProcessor.class
            );

            context.refresh();

            Object embeddingBean = context.getBean("ollamaEmbeddingModel");

            assertNotNull(embeddingBean);
            assertInstanceOf(EmbeddingModel.class, embeddingBean);
            assertTrue(
                    Proxy.isProxyClass(embeddingBean.getClass()),
                    "Query embedding cache should wrap the local embedding model"
            );

            OllamaConnectionDetails connectionDetails =
                    context.getBean(OllamaConnectionDetails.class);

            assertEquals(
                    "https://ollama.com",
                    connectionDetails.getBaseUrl(),
                    "Chat connection must remain configured for Ollama Cloud"
            );
        }
    }
}