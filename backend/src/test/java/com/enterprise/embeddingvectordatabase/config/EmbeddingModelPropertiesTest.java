package com.enterprise.embeddingvectordatabase.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EmbeddingModelPropertiesTest {

    private EmbeddingModelProperties validConfiguration() {
        EmbeddingModelProperties properties =
                new EmbeddingModelProperties();

        properties.setProvider("ollama");
        properties.setDefaultModel("nomic-embed-text");
        properties.setAllowedModels(
                "nomic-embed-text,all-minilm"
        );
        properties.setModelVersion("1");

        return properties;
    }

    @Test
    void shouldAcceptValidConfiguration() {
        assertDoesNotThrow(
                () -> validConfiguration().validateConfiguration()
        );
    }

    @Test
    void shouldRejectEmptyProvider() {
        EmbeddingModelProperties properties = validConfiguration();
        properties.setProvider(" ");

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    @Test
    void shouldRejectUnsupportedProvider() {
        EmbeddingModelProperties properties = validConfiguration();
        properties.setProvider("unsupported");

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    @Test
    void shouldRejectEmptyDefaultModel() {
        EmbeddingModelProperties properties = validConfiguration();
        properties.setDefaultModel("");

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    @Test
    void shouldRejectInvalidModelName() {
        EmbeddingModelProperties properties = validConfiguration();
        properties.setDefaultModel("invalid model name");

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    @Test
    void shouldRejectEmptyAllowedModels() {
        EmbeddingModelProperties properties = validConfiguration();
        properties.setAllowedModels("");

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    @Test
    void shouldRejectDuplicateAllowedModels() {
        EmbeddingModelProperties properties = validConfiguration();
        properties.setAllowedModels(
                "nomic-embed-text,nomic-embed-text"
        );

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    @Test
    void shouldRequireDefaultModelInAllowedModels() {
        EmbeddingModelProperties properties = validConfiguration();
        properties.setAllowedModels("all-minilm");

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    @Test
    void shouldRejectEmptyModelVersion() {
        EmbeddingModelProperties properties = validConfiguration();
        properties.setModelVersion("");

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    @Test
    void shouldRejectNullPropertiesAndExposeConfiguredGetters() {
        EmbeddingModelProperties valid = validConfiguration();
        assertEquals("ollama", valid.getProvider());
        assertEquals("nomic-embed-text", valid.getDefaultModel());
        assertEquals("nomic-embed-text,all-minilm", valid.getAllowedModels());
        assertEquals("1", valid.getModelVersion());

        EmbeddingModelProperties nullProvider = validConfiguration();
        nullProvider.setProvider(null);
        assertThrows(IllegalStateException.class, nullProvider::validateConfiguration);

        EmbeddingModelProperties nullDefault = validConfiguration();
        nullDefault.setDefaultModel(null);
        assertThrows(IllegalStateException.class, nullDefault::validateConfiguration);

        EmbeddingModelProperties nullAllowed = validConfiguration();
        nullAllowed.setAllowedModels(null);
        assertThrows(IllegalStateException.class, nullAllowed::validateConfiguration);

        EmbeddingModelProperties nullVersion = validConfiguration();
        nullVersion.setModelVersion(null);
        assertThrows(IllegalStateException.class, nullVersion::validateConfiguration);
    }
}
