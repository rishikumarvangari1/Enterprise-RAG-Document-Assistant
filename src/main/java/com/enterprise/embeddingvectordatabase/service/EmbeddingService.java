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
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.ollama.api.OllamaEmbeddingOptions;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class EmbeddingService {

    private static final Logger logger =
            LoggerFactory.getLogger(EmbeddingService.class);

    private final EmbeddingModel embeddingModel;

    @Value("${spring.ai.vectorstore.pgvector.dimensions:768}")
    private int expectedDimensions = 768;

    @Value("${app.embedding.default-model:nomic-embed-text}")
    private String defaultModel = "nomic-embed-text";

    @Value("${app.embedding.allowed-models:nomic-embed-text}")
    private String allowedModelsCsv = "nomic-embed-text";

    @Value("${app.embedding.cache.enabled:true}")
    private boolean cacheEnabled = true;

    @Value("${app.embedding.cache.max-size:1000}")
    private int cacheMaxSize = 1000;

    // Feature 7: L2 normalization is enabled by default.
    @Value("${app.embedding.normalize:true}")
    private boolean normalizationEnabled = true;

    // Thread-safe access is provided by synchronized cache methods.
    // Access-order LinkedHashMap provides LRU eviction.
    private final Map<String, float[]> embeddingCache =
            new LinkedHashMap<>(16, 0.75f, true);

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
            logger.debug("Embedding cache hit for default model");
            return cached;
        }

        logger.debug("Generating embedding using default model");

        try {
            float[] embedding = embeddingModel.embed(text);

            validateEmbedding(embedding);

            embedding = normalizeEmbedding(embedding);

            cacheEmbedding(model, text, embedding);

            return embedding.clone();

        } catch (IllegalArgumentException exception) {
            throw exception;

        } catch (RuntimeException exception) {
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

        validateText(text);
        text = preprocessText(text);

        String selectedModel = resolveModel(modelName);

        if (selectedModel.equals(getConfiguredDefaultModel())) {
            return generateEmbedding(text);
        }

        float[] cached = getCachedEmbedding(selectedModel, text);

        if (cached != null) {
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

        try {
            OllamaEmbeddingOptions options =
                    new OllamaEmbeddingOptions();

            options.setModel(selectedModel);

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

            return embedding.clone();

        } catch (IllegalArgumentException exception) {
            throw exception;

        } catch (RuntimeException exception) {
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

        validateTexts(texts);
        texts = preprocessTexts(texts);

        String selectedModel = resolveModel(modelName);

        if (selectedModel.equals(getConfiguredDefaultModel())) {
            return generateEmbeddings(texts);
        }

        logger.info(
                "Generating batch embeddings using selected model: {}",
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

    // =========================================================
    // 5. EMBEDDING CACHE MANAGEMENT
    // =========================================================

    private String cacheKey(String model, String text) {
        return model + "\u0000" + text;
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

    private List<float[]> generateBatchWithCache(
            List<String> texts,
            String model,
            boolean useDefaultModel) {

        List<float[]> results = new ArrayList<>(
                Collections.nCopies(texts.size(), null)
        );

        List<String> missingTexts = new ArrayList<>();
        List<Integer> missingIndexes = new ArrayList<>();

        // Check the cache first.
        for (int i = 0; i < texts.size(); i++) {

            float[] cached = getCachedEmbedding(
                    model,
                    texts.get(i)
            );

            if (cached != null) {
                results.set(i, cached);
            } else {
                missingTexts.add(texts.get(i));
                missingIndexes.add(i);
            }
        }

        // Nothing needs to be generated.
        if (missingTexts.isEmpty()) {
            logger.debug(
                    "All {} batch embeddings found in cache",
                    texts.size()
            );

            return results;
        }

        List<float[]> generated;

        if (useDefaultModel) {

            generated = embeddingModel.embed(missingTexts);

        } else {

            OllamaEmbeddingOptions options =
                    new OllamaEmbeddingOptions();

            options.setModel(model);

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

        // Normalize, restore original input order, and cache vectors.
        for (int i = 0; i < generated.size(); i++) {

            int originalIndex = missingIndexes.get(i);

            float[] embedding = normalizeEmbedding(generated.get(i));

            results.set(originalIndex, embedding.clone());

            cacheEmbedding(
                    model,
                    missingTexts.get(i),
                    embedding
            );
        }

        return results;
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
    }

    // =========================================================
    // 11. FEATURE 7: L2 EMBEDDING NORMALIZATION
    // =========================================================

    private float[] normalizeEmbedding(float[] embedding) {

        if (!normalizationEnabled) {
            return embedding.clone();
        }

        double sumOfSquares = 0.0;

        for (float value : embedding) {
            sumOfSquares += (double) value * value;
        }

        double magnitude = Math.sqrt(sumOfSquares);

        if (magnitude == 0.0 || !Double.isFinite(magnitude)) {
            throw new IllegalStateException(
                    "Cannot normalize a zero or invalid embedding vector"
            );
        }

        float[] normalized = new float[embedding.length];

        for (int i = 0; i < embedding.length; i++) {
            normalized[i] = (float) (embedding[i] / magnitude);
        }

        return normalized;
    }
}