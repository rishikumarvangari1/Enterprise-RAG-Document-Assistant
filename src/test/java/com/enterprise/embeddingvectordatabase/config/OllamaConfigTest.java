package com.enterprise.embeddingvectordatabase.config;

import org.junit.jupiter.api.Test;
import org.springframework.ai.model.ollama.autoconfigure.OllamaConnectionDetails;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class OllamaConfigTest {

    private final OllamaConfig ollamaConfig = new OllamaConfig();

    @Test
    void shouldNormalizeBaseUrlWithTrailingApi() {
        OllamaConnectionDetails details =
                ollamaConfig.ollamaConnectionDetails("https://ollama.com/api");
        assertEquals("https://ollama.com", details.getBaseUrl());
    }

    @Test
    void shouldNormalizeBaseUrlWithTrailingApiSlash() {
        OllamaConnectionDetails details =
                ollamaConfig.ollamaConnectionDetails("https://ollama.com/api/");
        assertEquals("https://ollama.com", details.getBaseUrl());
    }

    @Test
    void shouldKeepBaseUrlWithoutApiSuffix() {
        OllamaConnectionDetails details =
                ollamaConfig.ollamaConnectionDetails("http://localhost:11434/");
        assertEquals("http://localhost:11434", details.getBaseUrl());
    }

    @Test
    void shouldCreateRestAndWebClientCustomizers() {
        assertNotNull(ollamaConfig.ollamaRestClientCustomizer("test-key", 15, 60));
        assertNotNull(ollamaConfig.ollamaRestClientCustomizer("", 15, 60));
        assertNotNull(ollamaConfig.ollamaWebClientCustomizer("test-key"));
        assertNotNull(ollamaConfig.ollamaWebClientCustomizer(""));
    }
}
