package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;

class EmbeddingModelVersionServiceTest {

    private EmbeddingModelVersionService service;

    @BeforeEach
    void setUp() {
        service = new EmbeddingModelVersionService();

        ReflectionTestUtils.setField(
                service, "modelName", "nomic-embed-text:latest"
        );
        ReflectionTestUtils.setField(service, "modelVersion", "1");
        ReflectionTestUtils.setField(service, "provider", "ollama");
        ReflectionTestUtils.setField(service, "dimensions", 768);
    }

    @Test
    void shouldAddAllEmbeddingModelMetadataFields() {
        Map<String, Object> result =
                service.addModelVersionMetadata(Map.of("source", "test.txt"));

        assertEquals("nomic-embed-text:latest",
                result.get("embedding_model"));
        assertEquals("1", result.get("embedding_model_version"));
        assertEquals("ollama", result.get("embedding_provider"));
        assertEquals(768, result.get("embedding_dimensions"));
        assertEquals("test.txt", result.get("source"));
    }

    @Test
    void shouldSupportNullMetadata() {
        Map<String, Object> result =
                service.addModelVersionMetadata(null);

        assertEquals(4, result.size());
        assertEquals("nomic-embed-text:latest",
                result.get("embedding_model"));
        assertEquals("1", result.get("embedding_model_version"));
        assertEquals("ollama", result.get("embedding_provider"));
        assertEquals(768, result.get("embedding_dimensions"));
    }

    @Test
    void shouldPreserveExistingCustomMetadata() {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "document.pdf");
        metadata.put("page", 5);
        metadata.put("verified", true);

        Map<String, Object> result =
                service.addModelVersionMetadata(metadata);

        assertEquals("document.pdf", result.get("source"));
        assertEquals(5, result.get("page"));
        assertEquals(true, result.get("verified"));
    }

    @Test
    void shouldOverwriteIncorrectReservedMetadataValues() {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("embedding_model", "old-model");
        metadata.put("embedding_model_version", "old-version");
        metadata.put("embedding_provider", "old-provider");
        metadata.put("embedding_dimensions", 384);

        Map<String, Object> result =
                service.addModelVersionMetadata(metadata);

        assertEquals("nomic-embed-text:latest",
                result.get("embedding_model"));
        assertEquals("1", result.get("embedding_model_version"));
        assertEquals("ollama", result.get("embedding_provider"));
        assertEquals(768, result.get("embedding_dimensions"));
    }

    @Test
    void shouldNotModifyOriginalMetadataMap() {
        Map<String, Object> metadata =
                new LinkedHashMap<>(Map.of("source", "test.txt"));

        Map<String, Object> result =
                service.addModelVersionMetadata(metadata);

        assertFalse(metadata.containsKey("embedding_model"));
        assertEquals("test.txt", metadata.get("source"));
        assertEquals("nomic-embed-text:latest",
                result.get("embedding_model"));
    }

    @Test
    void shouldUseUnknownProviderWhenProviderIsBlank() {
        ReflectionTestUtils.setField(service, "provider", " ");

        Map<String, Object> result =
                service.addModelVersionMetadata(Map.of());

        assertEquals("unknown", result.get("embedding_provider"));

        ReflectionTestUtils.setField(service, "provider", null);
        Map<String, Object> nullResult =
                service.addModelVersionMetadata(Map.of());
        assertEquals("unknown", nullResult.get("embedding_provider"));
    }

    @Test
    void shouldRejectZeroDimensions() {
        ReflectionTestUtils.setField(service, "dimensions", 0);

        assertThrows(IllegalStateException.class,
                () -> service.addModelVersionMetadata(Map.of()));
    }

    @Test
    void shouldRejectNegativeDimensions() {
        ReflectionTestUtils.setField(service, "dimensions", -1);

        assertThrows(IllegalStateException.class,
                () -> service.addModelVersionMetadata(Map.of()));
    }

    @Test
    void shouldRejectBlankModelName() {
        ReflectionTestUtils.setField(service, "modelName", " ");

        assertThrows(IllegalStateException.class,
                () -> service.addModelVersionMetadata(Map.of()));
    }

    @Test
    void shouldRejectNullModelName() {
        ReflectionTestUtils.setField(service, "modelName", null);

        assertThrows(IllegalStateException.class,
                () -> service.addModelVersionMetadata(Map.of()));
    }

    @Test
    void shouldRejectBlankModelVersion() {
        ReflectionTestUtils.setField(service, "modelVersion", " ");

        assertThrows(IllegalStateException.class,
                () -> service.addModelVersionMetadata(Map.of()));
    }

    @Test
    void shouldRejectNullModelVersion() {
        ReflectionTestUtils.setField(service, "modelVersion", null);

        assertThrows(IllegalStateException.class,
                () -> service.addModelVersionMetadata(Map.of()));
    }
}