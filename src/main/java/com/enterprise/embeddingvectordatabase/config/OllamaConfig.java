package com.enterprise.embeddingvectordatabase.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.model.ollama.autoconfigure.OllamaConnectionDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.reactive.function.client.ClientRequest;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * Configures Ollama Cloud connectivity, base URL normalization, HTTP timeouts,
 * and Bearer token authentication for Spring AI's Ollama RestClient and WebClient.
 */
@Configuration
public class OllamaConfig {

    private static final Logger logger = LoggerFactory.getLogger(OllamaConfig.class);

    @Bean
    public OllamaConnectionDetails ollamaConnectionDetails(
            @Value("${spring.ai.ollama.base-url:https://ollama.com/api}") String rawBaseUrl) {

        String normalized = normalizeBaseUrl(rawBaseUrl);
        logger.info("Ollama connection details configured");
        return () -> normalized;
    }

    @Bean
    public RestClientCustomizer ollamaRestClientCustomizer(
            @Value("${app.ollama.api-key:}") String apiKey,
            @Value("${app.ollama.connect-timeout-seconds:15}") long connectTimeoutSeconds,
            @Value("${app.ollama.read-timeout-seconds:60}") long readTimeoutSeconds) {

        if (connectTimeoutSeconds <= 0 || readTimeoutSeconds <= 0) {
            throw new IllegalArgumentException(
                    "Ollama HTTP timeout values must be positive."
            );
        }

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(connectTimeoutSeconds))
                .build();

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(readTimeoutSeconds));

        String trimmedKey = apiKey == null ? "" : apiKey.trim();
        boolean hasApiKey = !trimmedKey.isEmpty();
        if (hasApiKey) {
            logger.info("Ollama API key authentication is enabled");
        } else {
            logger.warn("Ollama API key is not configured; requests will be sent unauthenticated");
        }

        return builder -> {
            builder.requestFactory(requestFactory);
            if (hasApiKey) {
                builder.requestInterceptor((request, body, execution) -> {
                    request.getHeaders().setBearerAuth(trimmedKey);
                    return execution.execute(request, body);
                });
            }
        };
    }

    @Bean
    public WebClientCustomizer ollamaWebClientCustomizer(
            @Value("${app.ollama.api-key:}") String apiKey) {

        String trimmedKey = apiKey == null ? "" : apiKey.trim();
        if (trimmedKey.isEmpty()) {
            return builder -> {
            };
        }

        return builder -> builder.filter((request, next) -> {
            ClientRequest authenticated = ClientRequest.from(request)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + trimmedKey)
                    .build();
            return next.exchange(authenticated);
        });
    }

    static String normalizeBaseUrl(String rawBaseUrl) {
        if (rawBaseUrl == null || rawBaseUrl.isBlank()) {
            return "https://ollama.com";
        }
        String trimmed = rawBaseUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.endsWith("/api")) {
            trimmed = trimmed.substring(0, trimmed.length() - 4);
        }
        return trimmed;
    }
}
