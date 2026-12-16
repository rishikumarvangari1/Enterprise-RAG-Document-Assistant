package com.enterprise.embeddingvectordatabase.config;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

import jakarta.annotation.PostConstruct;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.embedding")
public class EmbeddingModelProperties {

    private static final Pattern MODEL_NAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:/-]*$");

    private String provider = "ollama";

    private String defaultModel = "nomic-embed-text:latest";

    private String allowedModels = "nomic-embed-text:latest";

    private String modelVersion = "1";

    @PostConstruct
    public void validateConfiguration() {

        if (provider == null || provider.isBlank()) {
            throw new IllegalStateException(
                    "Embedding provider must be configured"
            );
        }

        if (!"ollama".equalsIgnoreCase(provider.trim())) {
            throw new IllegalStateException(
                    "Unsupported embedding provider: " + provider
            );
        }

        validateModelName(defaultModel, "Default embedding model");

        if (allowedModels == null || allowedModels.isBlank()) {
            throw new IllegalStateException(
                    "Allowed embedding models must be configured"
            );
        }

        Set<String> models = new LinkedHashSet<>();

        Arrays.stream(allowedModels.split(","))
                .map(String::trim)
                .forEach(model -> {
                    validateModelName(model, "Allowed embedding model");

                    if (!models.add(model)) {
                        throw new IllegalStateException(
                                "Duplicate embedding model configured: " + model
                        );
                    }
                });

        if (!models.contains(defaultModel.trim())) {
            throw new IllegalStateException(
                    "Default embedding model must be included in allowed models"
            );
        }

        if (modelVersion == null || modelVersion.isBlank()) {
            throw new IllegalStateException(
                    "Embedding model version must be configured"
            );
        }
    }

    private void validateModelName(String model, String description) {

        if (model == null || model.isBlank()) {
            throw new IllegalStateException(
                    description + " must not be empty"
            );
        }

        if (!MODEL_NAME_PATTERN.matcher(model.trim()).matches()) {
            throw new IllegalStateException(
                    description + " contains invalid characters"
            );
        }
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getDefaultModel() {
        return defaultModel;
    }

    public void setDefaultModel(String defaultModel) {
        this.defaultModel = defaultModel;
    }

    public String getAllowedModels() {
        return allowedModels;
    }

    public void setAllowedModels(String allowedModels) {
        this.allowedModels = allowedModels;
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public void setModelVersion(String modelVersion) {
        this.modelVersion = modelVersion;
    }
}
