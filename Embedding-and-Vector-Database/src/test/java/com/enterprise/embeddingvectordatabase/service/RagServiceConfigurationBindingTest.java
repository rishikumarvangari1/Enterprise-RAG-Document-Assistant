package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;

class RagServiceConfigurationBindingTest {

    private ApplicationContextRunner contextRunner() {
        return new ApplicationContextRunner()
                .withBean(RagService.class, () -> new RagService(
                        mock(VectorStoreService.class),
                        mock(ChatModel.class),
                        null,
                        null,
                        null,
                        mock(SemanticDuplicateFilteringService.class),
                        null
                ));
    }

    @Test
    void shouldBindConfiguredRagFeatureProperties() {
        contextRunner()
                .withPropertyValues(
                        "app.retrieval.context-aware.enabled=false",
                        "app.retrieval.context-aware.max-context-chars=2300",
                        "app.retrieval.semantic-deduplication.enabled=false",
                        "app.retrieval.semantic-deduplication.similarity-threshold=0.87",
                        "app.mmr.enabled=false",
                        "app.mmr.lambda=0.65",
                        "app.reranking.enabled=false"
                )
                .run(context -> {
                    assertEquals(null, context.getStartupFailure());

                    RagService service = context.getBean(RagService.class);
                    assertNotNull(service);

                    assertEquals(false, ReflectionTestUtils.getField(service, "contextAwareEnabled"));
                    assertEquals(2300, ReflectionTestUtils.getField(service, "maximumConversationContextChars"));
                    assertEquals(false, ReflectionTestUtils.getField(service, "semanticDeduplicationEnabled"));
                    assertEquals(0.87, (double) ReflectionTestUtils.getField(service, "semanticDuplicateThreshold"), 0.000001);
                    assertEquals(false, ReflectionTestUtils.getField(service, "mmrEnabled"));
                    assertEquals(0.65, (double) ReflectionTestUtils.getField(service, "mmrLambda"), 0.000001);
                    assertEquals(false, ReflectionTestUtils.getField(service, "rerankingEnabled"));
                });
    }

    @Test
    void shouldUseDefaultRagFeaturePropertiesWhenNotOverridden() {
        contextRunner().run(context -> {
            assertEquals(null, context.getStartupFailure());

            RagService service = context.getBean(RagService.class);
            assertNotNull(service);

            assertEquals(true, ReflectionTestUtils.getField(service, "contextAwareEnabled"));
            assertEquals(4000, ReflectionTestUtils.getField(service, "maximumConversationContextChars"));
            assertEquals(true, ReflectionTestUtils.getField(service, "semanticDeduplicationEnabled"));
            assertEquals(0.92, (double) ReflectionTestUtils.getField(service, "semanticDuplicateThreshold"), 0.000001);
            assertEquals(true, ReflectionTestUtils.getField(service, "mmrEnabled"));
            assertEquals(0.7, (double) ReflectionTestUtils.getField(service, "mmrLambda"), 0.000001);
            assertEquals(true, ReflectionTestUtils.getField(service, "rerankingEnabled"));
        });
    }
}