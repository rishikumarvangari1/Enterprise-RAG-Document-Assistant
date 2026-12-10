package com.enterprise.embeddingvectordatabase.config;

import java.time.Duration;

import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaEmbeddingOptions;
import org.springframework.ai.ollama.management.ModelManagementOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class LocalOllamaEmbeddingConfig {

    @Bean(name = "ollamaEmbeddingModel")
    public OllamaEmbeddingModel ollamaEmbeddingModel(
            @Value("${app.ollama.embedding-base-url:http://localhost:11434}")
            String baseUrl,
            @Value("${app.embedding.default-model:nomic-embed-text:latest}")
            String model,
            @Value("${spring.ai.vectorstore.pgvector.dimensions:768}")
            int dimensions,
            @Value("${app.ollama.connect-timeout-seconds:15}")
            long connectTimeoutSeconds,
            @Value("${app.ollama.read-timeout-seconds:60}")
            long readTimeoutSeconds,
            @Value("${app.ollama.api-key:}")
            String apiKey) {

        if (connectTimeoutSeconds <= 0 || readTimeoutSeconds <= 0) {
            throw new IllegalArgumentException(
                    "Ollama HTTP timeout values must be positive."
            );
        }

        SimpleClientHttpRequestFactory requestFactory =
                new SimpleClientHttpRequestFactory();

        requestFactory.setConnectTimeout(
                Duration.ofSeconds(connectTimeoutSeconds)
        );
        requestFactory.setReadTimeout(
                Duration.ofSeconds(readTimeoutSeconds)
        );

        RestClient.Builder restClientBuilder = RestClient.builder()
                .requestFactory(requestFactory);

        if (apiKey != null && !apiKey.isBlank()) {
            String bearerToken = apiKey.trim();
            restClientBuilder.requestInterceptor(
                    (request, body, execution) -> {
                        request.getHeaders().setBearerAuth(bearerToken);
                        return execution.execute(request, body);
                    }
            );
        }

        OllamaApi ollamaApi = OllamaApi.builder()
                .baseUrl(baseUrl)
                .restClientBuilder(restClientBuilder)
                .build();

        OllamaEmbeddingOptions options = OllamaEmbeddingOptions.builder()
                .model(model)
                .dimensions(dimensions)
                .build();

        return OllamaEmbeddingModel.builder()
                .ollamaApi(ollamaApi)
                .options(options)
                .observationRegistry(ObservationRegistry.create())
                .modelManagementOptions(ModelManagementOptions.defaults())
                .build();
    }
}