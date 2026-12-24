
package com.enterprise.embeddingvectordatabase.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.ollama.api.OllamaEmbeddingOptions;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.enterprise.embeddingvectordatabase.monitoring.EmbeddingMetrics;
import org.springframework.stereotype.Service;

@Service
public class EmbeddingService {

    private static final Logger logger =
            LoggerFactory.getLogger(EmbeddingService.class);

    private final EmbeddingModel embeddingModel;

    private EmbeddingMetrics embeddingMetrics = new EmbeddingMetrics();

    @Autowired
    public void setEmbeddingMetrics(EmbeddingMetrics embeddingMetrics) {
        this.embeddingMetrics = embeddingMetrics;
    }

    @Value("${spring.ai.vectorstore.pgvector.dimensions:768}")
    private int expectedDimensions = 768;

    @Value("${app.embedding.default-model:nomic-embed-text:latest}")
    private String defaultModel = "nomic-embed-text:latest";

    @Value("${app.embedding.allowed-models:nomic-embed-text:latest}")
    private String allowedModelsCsv = "nomic-embed-text:latest";

    @Value("${app.embedding.provider:ollama}")
    private String embeddingProvider = "ollama";

    @Value("${app.embedding.model-version:1}")
    private String modelVersion = "1";

    // Feature 6: Embedding caching.
    @Value("${app.embedding.cache.enabled:true}")
    private boolean cacheEnabled = true;

    @Value("${app.embedding.cache.max-size:1000}")
    private int cacheMaxSize = 1000;

    private final Map<String, float[]> embeddingCache =
            new LinkedHashMap<>(16, 0.75f, true);

    // Feature 7: L2 embedding normalization.
    @Value("${app.embedding.normalize:true}")
    private boolean normalizationEnabled = true;

    // Feature 8: Embedding quality validation.
    @Value("${app.embedding.quality.min-magnitude:1.0E-12}")
    private double minimumEmbeddingMagnitude = 1.0E-12;

    @Value("${app.embedding.quality.normalized-tolerance:0.001}")
    private double normalizedMagnitudeTolerance = 0.001;

    @Value("${app.embedding.max-input-chars:32000}")
    private int maxInputChars = 32000;

    @Value("${app.embedding.retry.max-attempts:2}")
    private int retryMaxAttempts = 2;

    @Value("${app.embedding.retry.initial-delay-ms:100}")
    private long retryInitialDelayMs = 100L;

    public EmbeddingService(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    // =========================================================
    // 1. DEFAULT SINGLE EMBEDDING GENERATION
    // =========================================================

    public float[] generateEmbedding(String text) {

        validateText(text);
        text = preprocessText(text);

        String model = getConfiguredDefaultModel();

        float[] cached = getCachedEmbedding(model, text);

        if (cached != null) {
            embeddingMetrics.recordCacheHits(1);
            logger.debug("Embedding cache hit for default model");
            return cached;
        }

        logger.debug("Generating embedding using default model");

        long startedAt = System.nanoTime();

        final String processedText = text;
        try {
            float[] embedding = invokeWithRetry(() -> embeddingModel.embed(processedText));

            validateEmbedding(embedding);

            embedding = normalizeEmbedding(embedding);

            cacheEmbedding(model, text, embedding);

            embeddingMetrics.recordSuccess(System.nanoTime() - startedAt, 1, false, 1, 0);
            return embedding.clone();

        } catch (IllegalArgumentException exception) {
            embeddingMetrics.recordFailure(System.nanoTime() - startedAt, false, 1, 0);
            throw exception;

        } catch (RuntimeException exception) {
            embeddingMetrics.recordFailure(System.nanoTime() - startedAt, false, 1, 0);
            logger.error("Failed to generate embedding", exception);

            throw new IllegalStateException(
                    "Embedding generation failed",
                    exception
            );
        }
    }

    // =========================================================
    // 2. SINGLE EMBEDDING USING SELECTED MODEL
    // =========================================================

    public float[] generateEmbedding(
            String text,
            String modelName) {

        String selectedModel = resolveModel(modelName);

        if (selectedModel.equals(getConfiguredDefaultModel())) {
            return generateEmbedding(text);
        }

        validateText(text);
        text = preprocessText(text);

        float[] cached = getCachedEmbedding(selectedModel, text);

        if (cached != null) {
            embeddingMetrics.recordCacheHits(1);
logger.debug(
                    "Embedding cache hit for model {}",
                    selectedModel
            );
            return cached;
        }

        logger.info(
                "Generating embedding using selected model: {}",
                selectedModel
        );

        long startedAt = System.nanoTime();

        try {
            OllamaEmbeddingOptions options = OllamaEmbeddingOptions.builder()

                    .model(selectedModel)

                    .build();

            EmbeddingRequest request = new EmbeddingRequest(
                    List.of(text),
                    options
            );

            EmbeddingResponse response =
                    embeddingModel.call(request);

            if (response == null
                    || response.getResults() == null
                    || response.getResults().size() != 1) {

                throw new IllegalStateException(
                        "Selected model returned an invalid embedding response"
                );
            }

            float[] embedding = response.getResults()
                    .get(0)
                    .getOutput();

            validateEmbedding(embedding);

            embedding = normalizeEmbedding(embedding);

            cacheEmbedding(selectedModel, text, embedding);
            embeddingMetrics.recordSuccess(System.nanoTime() - startedAt, 1, false, 1, 0);

            return embedding.clone();

        } catch (IllegalArgumentException exception) {
            embeddingMetrics.recordFailure(System.nanoTime() - startedAt, false, 1, 0);
            throw exception;

        } catch (RuntimeException exception) {
            embeddingMetrics.recordFailure(System.nanoTime() - startedAt, false, 1, 0);
            logger.error(
                    "Embedding generation failed for model {}",
                    selectedModel,
                    exception
            );

            throw new IllegalStateException(
                    "Embedding generation failed for selected model",
                    exception
            );
        }
    }

    // =========================================================
    // 3. DEFAULT BATCH EMBEDDING GENERATION
    // =========================================================

    public List<float[]> generateEmbeddings(List<String> texts) {

        validateTexts(texts);
        texts = preprocessTexts(texts);

        try {
            return generateBatchWithCache(
                    texts,
                    getConfiguredDefaultModel(),
                    true
            );

        } catch (IllegalArgumentException exception) {
            throw exception;

        } catch (RuntimeException exception) {
            logger.error(
                    "Batch embedding generation failed",
                    exception
            );

            throw new IllegalStateException(
                    "Batch embedding generation failed",
                    exception
            );
        }
    }

    // =========================================================
    // 4. BATCH EMBEDDING USING SELECTED MODEL
    // =========================================================

    public List<float[]> generateEmbeddings(
            List<String> texts,
            String modelName) {

        String selectedModel = resolveModel(modelName);

        if (selectedModel.equals(getConfiguredDefaultModel())) {
            return generateEmbeddings(texts);
        }

        validateTexts(texts);
        texts = preprocessTexts(texts);

        logger.info(
                "Generating batch embeddings using model: {}",
                selectedModel
        );

        try {
            return generateBatchWithCache(
                    texts,
                    selectedModel,
                    false
            );

        } catch (IllegalArgumentException exception) {
            throw exception;

        } catch (RuntimeException exception) {
            logger.error(
                    "Batch embedding generation failed for model {}",
                    selectedModel,
                    exception
            );

            throw new IllegalStateException(
                    "Batch embedding generation failed for selected model",
                    exception
            );
        }
    }

    public CompletableFuture<List<float[]>> generateEmbeddingsAsync(
            List<String> texts,
            String modelName) {

        return CompletableFuture.supplyAsync(() ->
                modelName == null || modelName.isBlank()
                        ? generateEmbeddings(texts)
                        : generateEmbeddings(texts, modelName));
    }

    // =========================================================
    // 5. FEATURE 6: EMBEDDING CACHE MANAGEMENT
    // =========================================================

    private String cacheKey(String model, String text) {
        return String.valueOf(embeddingProvider) + "\u0000"
                + String.valueOf(model) + "\u0000"
                + String.valueOf(modelVersion) + "\u0000"
                + expectedDimensions + "\u0000"
                + normalizationEnabled + "\u0000"
                + text;
    }

    private synchronized float[] getCachedEmbedding(
            String model,
            String text) {

        if (!cacheEnabled || cacheMaxSize <= 0) {
            return null;
        }

        float[] cached = embeddingCache.get(
                cacheKey(model, text)
        );

        return cached == null ? null : cached.clone();
    }

    private synchronized void cacheEmbedding(
            String model,
            String text,
            float[] embedding) {

        if (!cacheEnabled || cacheMaxSize <= 0) {
            return;
        }

        String key = cacheKey(model, text);

        embeddingCache.put(key, embedding.clone());

        while (embeddingCache.size() > cacheMaxSize) {

            Iterator<String> iterator =
                    embeddingCache.keySet().iterator();

            if (iterator.hasNext()) {
                iterator.next();
                iterator.remove();
            }
        }
    }

    public synchronized int clearCache() {
        int evicted = embeddingCache.size();
        embeddingCache.clear();
        return evicted;
    }

    public synchronized Map<String, Object> getEmbeddingInfo() {
        Set<String> allowedModels = Arrays
                .stream(getAllowedModelsCsv().split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));

        String configuredDefault = getConfiguredDefaultModel();
        if (!configuredDefault.isEmpty()) {
            allowedModels.add(configuredDefault);
        }

        Map<String, Object> info = new LinkedHashMap<>();
        info.put("provider", embeddingProvider);
        info.put("defaultModel", configuredDefault);
        info.put("allowedModels", new ArrayList<>(allowedModels));
        info.put("modelVersion", modelVersion);
        info.put("expectedDimensions", expectedDimensions);
        info.put("normalizationEnabled", normalizationEnabled);
        info.put("cacheEnabled", cacheEnabled);
        info.put("cacheMaxSize", cacheMaxSize);
        info.put("cacheSize", embeddingCache.size());
        return info;
    }

    private List<float[]> generateBatchWithCache(
            List<String> texts,
            String model,
            boolean useDefaultModel) {

        List<float[]> results = new ArrayList<>(
                Collections.nCopies(texts.size(), null)
        );

        Map<String, List<Integer>> missingIndexesByText =
                new LinkedHashMap<>();

        int cacheHitCount = 0;

        for (int i = 0; i < texts.size(); i++) {

            String text = texts.get(i);

            float[] cached = getCachedEmbedding(model, text);

            if (cached != null) {
                results.set(i, cached);
                cacheHitCount++;
            } else {
                missingIndexesByText
                        .computeIfAbsent(text, key -> new ArrayList<>())
                        .add(i);
            }
        }

        embeddingMetrics.recordCacheHits(cacheHitCount);

        if (missingIndexesByText.isEmpty()) {
            logger.debug(
                    "All {} batch embeddings found in cache",
                    texts.size()
            );

            return results;
        }

        List<String> missingTexts = new ArrayList<>(
                missingIndexesByText.keySet()
        );

        long startedAt = System.nanoTime();

        try {
            List<float[]> generated;

            if (useDefaultModel) {

                generated = embeddingModel.embed(missingTexts);

            } else {

                OllamaEmbeddingOptions options =
                        OllamaEmbeddingOptions.builder()
                                .model(model)
                                .build();

                EmbeddingRequest request = new EmbeddingRequest(
                        missingTexts,
                        options
                );

                EmbeddingResponse response =
                        embeddingModel.call(request);

                if (response == null
                        || response.getResults() == null
                        || response.getResults().size() != missingTexts.size()) {

                    throw new IllegalStateException(
                            "Embedding model returned an unexpected number of vectors"
                    );
                }

                generated = new ArrayList<>();

                response.getResults().forEach(
                        result -> generated.add(result.getOutput())
                );
            }

            validateEmbeddingBatch(
                    generated,
                    missingTexts.size()
            );

            for (int i = 0; i < generated.size(); i++) {

                String text = missingTexts.get(i);

                float[] embedding = normalizeEmbedding(generated.get(i));

                for (int originalIndex : missingIndexesByText.get(text)) {
                    results.set(originalIndex, embedding.clone());
                }

                cacheEmbedding(
                        model,
                        text,
                        embedding
                );
            }

            embeddingMetrics.recordSuccess(
                    System.nanoTime() - startedAt,
                    generated.size(),
                    true,
                    texts.size(),
                    0
            );

            return results;

        } catch (RuntimeException exception) {

            embeddingMetrics.recordFailure(
                    System.nanoTime() - startedAt,
                    true,
                    texts.size(),
                    0
            );

            throw exception;
        }
    }
    // =========================================================
    // 6. AUTOMATIC TEXT PREPROCESSING
    // =========================================================

    private String preprocessText(String text) {

        if (text == null) {
            throw new IllegalArgumentException(
                    "Input text cannot be null"
            );
        }

        String cleanedText = Normalizer.normalize(
                text,
                Normalizer.Form.NFC
        );

        cleanedText = cleanedText
                .replace("\r\n", "\n")
                .replace("\r", "\n");

        cleanedText = cleanedText.replaceAll(
                "[\\p{Cc}&&[^\\n\\t]]",
                ""
        );

        cleanedText = cleanedText.replaceAll(
                "[\\p{Zs}\\t\\f]+",
                " "
        );

        cleanedText = Arrays.stream(
                cleanedText.split("\n", -1)
        )
                .map(String::strip)
                .collect(Collectors.joining("\n"));

        cleanedText = cleanedText.replaceAll(
                "\\n{3,}",
                "\n\n"
        );

        cleanedText = cleanedText.strip();

        if (cleanedText.isEmpty()) {
            throw new IllegalArgumentException(
                    "Input text contains no readable content after preprocessing"
            );
        }

        return cleanedText;
    }

    private List<String> preprocessTexts(List<String> texts) {

        return texts.stream()
                .map(this::preprocessText)
                .collect(Collectors.toList());
    }

    // =========================================================
    // 7. MODEL SELECTION AND ALLOWLIST VALIDATION
    // =========================================================

    private String resolveModel(String requestedModel) {

        String configuredDefault = getConfiguredDefaultModel();

        String selectedModel =
                requestedModel == null || requestedModel.isBlank()
                        ? configuredDefault
                        : requestedModel.trim();

        if (selectedModel.isEmpty()) {
            throw new IllegalStateException(
                    "Default embedding model is not configured"
            );
        }

        Set<String> allowedModels = Arrays
                .stream(getAllowedModelsCsv().split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toSet());

        if (!configuredDefault.isEmpty()) {
            allowedModels.add(configuredDefault);
        }

        if (!allowedModels.contains(selectedModel)) {
            throw new IllegalArgumentException(
                    "Embedding model is not allowed: " + selectedModel
            );
        }

        return selectedModel;
    }

    private String getConfiguredDefaultModel() {

        return defaultModel == null
                ? ""
                : defaultModel.trim();
    }

    private String getAllowedModelsCsv() {

        return allowedModelsCsv == null
                ? ""
                : allowedModelsCsv;
    }

    // =========================================================
    // 8. INPUT VALIDATION
    // =========================================================

    private void validateText(String text) {

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Input text cannot be null or empty"
            );
        }

        if (maxInputChars > 0 && text.length() > maxInputChars) {
            throw new IllegalArgumentException(
                    "Input text exceeds maximum allowed length of "
                            + maxInputChars + " characters"
            );
        }
    }

    private <T> T invokeWithRetry(java.util.function.Supplier<T> action) {
        int attempts = Math.max(1, retryMaxAttempts);
        long delay = Math.max(0L, retryInitialDelayMs);

        RuntimeException lastException = null;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return action.get();
            } catch (IllegalArgumentException exception) {
                throw exception;
            } catch (RuntimeException exception) {
                lastException = exception;
                if (attempt == attempts) {
                    throw exception;
                }
                if (delay > 0L) {
                    try {
                        Thread.sleep(delay);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw exception;
                    }
                    delay *= 2L;
                }
            }
        }
        throw lastException;
    }

    private void validateTexts(List<String> texts) {

        if (texts == null || texts.isEmpty()) {
            throw new IllegalArgumentException(
                    "Input text list cannot be null or empty"
            );
        }

        for (String text : texts) {
            validateText(text);
        }
    }

    // =========================================================
    // 9. BATCH EMBEDDING VALIDATION
    // =========================================================

    private void validateEmbeddingBatch(
            List<float[]> embeddings,
            int expectedCount) {

        if (embeddings == null
                || embeddings.size() != expectedCount) {

            throw new IllegalStateException(
                    "Embedding model returned an unexpected number of vectors"
            );
        }

        for (float[] embedding : embeddings) {
            validateEmbedding(embedding);
        }
    }

    // =========================================================
    // 10. INDIVIDUAL EMBEDDING VALIDATION
    // =========================================================

    private void validateEmbedding(float[] embedding) {

        if (embedding == null || embedding.length == 0) {
            throw new IllegalStateException(
                    "Embedding model returned an empty vector"
            );
        }

        if (expectedDimensions <= 0) {
            throw new IllegalStateException(
                    "Expected embedding dimensions must be positive"
            );
        }

        if (embedding.length != expectedDimensions) {
            throw new IllegalStateException(
                    "Invalid embedding dimensions. Expected "
                            + expectedDimensions
                            + " but received "
                            + embedding.length
            );
        }

        for (float value : embedding) {

            if (!Float.isFinite(value)) {
                throw new IllegalStateException(
                        "Embedding contains an invalid numeric value"
                );
            }
        }

        // Feature 8: Validate vector magnitude before normalization.
        validateEmbeddingQuality(embedding);
    }

    // =========================================================
    // 11. FEATURE 7: L2 EMBEDDING NORMALIZATION
    // =========================================================

    private float[] normalizeEmbedding(float[] embedding) {

        if (!normalizationEnabled) {
            return embedding.clone();
        }

        double magnitude = calculateMagnitude(embedding);

        // Quality validation already checks the configured minimum.
        if (!Double.isFinite(magnitude) || magnitude == 0.0) {
            throw new IllegalStateException(
                    "Cannot normalize a zero or invalid embedding vector"
            );
        }

        float[] normalized = new float[embedding.length];

        for (int i = 0; i < embedding.length; i++) {
            normalized[i] = (float) (embedding[i] / magnitude);
        }

        // Feature 8: Verify normalized output quality.
        validateNormalizedEmbedding(normalized);

        return normalized;
    }

    // =========================================================
    // 12. FEATURE 8: EMBEDDING QUALITY VALIDATION
    // =========================================================

    private void validateEmbeddingQuality(float[] embedding) {

        if (!Double.isFinite(minimumEmbeddingMagnitude)
                || minimumEmbeddingMagnitude <= 0.0) {

            throw new IllegalStateException(
                    "Minimum embedding magnitude must be positive and finite"
            );
        }

        double magnitude = calculateMagnitude(embedding);

        if (!Double.isFinite(magnitude)
                || magnitude < minimumEmbeddingMagnitude) {

            throw new IllegalStateException(
                    "Embedding quality validation failed: "
                            + "vector magnitude is too small"
            );
        }
    }

    private double calculateMagnitude(float[] embedding) {

        double sumOfSquares = 0.0;

        for (float value : embedding) {
            sumOfSquares += (double) value * value;
        }

        return Math.sqrt(sumOfSquares);
    }

    private void validateNormalizedEmbedding(float[] embedding) {

        if (!normalizationEnabled) {
            return;
        }

        if (!Double.isFinite(normalizedMagnitudeTolerance)
                || normalizedMagnitudeTolerance < 0.0) {

            throw new IllegalStateException(
                    "Normalized magnitude tolerance must be finite "
                            + "and non-negative"
            );
        }

        double magnitude = calculateMagnitude(embedding);

        if (!Double.isFinite(magnitude)
                || Math.abs(magnitude - 1.0)
                        > normalizedMagnitudeTolerance) {

            throw new IllegalStateException(
                    "Embedding quality validation failed: "
                            + "normalized vector magnitude is invalid"
            );
        }
    }
}
