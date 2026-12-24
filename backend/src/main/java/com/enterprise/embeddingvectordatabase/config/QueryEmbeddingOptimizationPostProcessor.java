package com.enterprise.embeddingvectordatabase.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Optimizes repeated PGVector query embedding generation by caching calls
 * made through Spring AI's Ollama EmbeddingModel.
 *
 * Only embed(String) is intercepted. All other model operations are delegated
 * directly to the original Ollama model.
 */
@Component
public class QueryEmbeddingOptimizationPostProcessor implements BeanPostProcessor {

    private static final String TARGET_BEAN_NAME = "ollamaEmbeddingModel";

    private final boolean cacheEnabled;
    private final int maximumCacheSize;
    private final String provider;
    private final String modelName;
    private final String modelVersion;
    private final int dimensions;

    private final Map<String, float[]> queryEmbeddingCache;

    public QueryEmbeddingOptimizationPostProcessor(
            @Value("${app.retrieval.query-embedding-cache.enabled:${QUERY_EMBEDDING_CACHE_ENABLED:true}}")
            boolean cacheEnabled,
            @Value("${app.retrieval.query-embedding-cache.max-size:${QUERY_EMBEDDING_CACHE_MAX_SIZE:500}}")
            int maximumCacheSize,
            @Value("${app.embedding.provider:ollama}") String provider,
            @Value("${app.embedding.default-model:nomic-embed-text:latest}") String modelName,
            @Value("${app.embedding.model-version:1}") String modelVersion,
            @Value("${spring.ai.vectorstore.pgvector.dimensions:768}") int dimensions) {

        this.cacheEnabled = cacheEnabled;
        this.maximumCacheSize = Math.max(0, maximumCacheSize);
        this.provider = provider;
        this.modelName = modelName;
        this.modelVersion = modelVersion;
        this.dimensions = dimensions;

        this.queryEmbeddingCache = new LinkedHashMap<>(16, 0.75f, true);
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {

        if (!TARGET_BEAN_NAME.equals(beanName)
                || !(bean instanceof EmbeddingModel embeddingModel)
                || !cacheEnabled
                || maximumCacheSize <= 0) {
            return bean;
        }

        return Proxy.newProxyInstance(
                EmbeddingModel.class.getClassLoader(),
                new Class<?>[]{EmbeddingModel.class},
                (proxy, method, args) -> invokeWithQueryCache(
                        embeddingModel, method, args));
    }

    private Object invokeWithQueryCache(
            EmbeddingModel delegate,
            Method method,
            Object[] args) throws Throwable {

        boolean isStringEmbeddingCall =
                "embed".equals(method.getName())
                        && method.getParameterCount() == 1
                        && method.getParameterTypes()[0] == String.class;

        if (!isStringEmbeddingCall) {
            return invokeDelegate(delegate, method, args);
        }

        String query = (String) args[0];

        if (query == null || query.isBlank()) {
            return invokeDelegate(delegate, method, args);
        }

        String key = buildCacheKey(query);

        synchronized (queryEmbeddingCache) {
            float[] cached = queryEmbeddingCache.get(key);
            if (cached != null) {
                return cached.clone();
            }
        }

        Object result = invokeDelegate(delegate, method, args);

        if (!(result instanceof float[] embedding)) {
            return result;
        }

        float[] safeEmbedding = embedding.clone();

        synchronized (queryEmbeddingCache) {
            float[] existing = queryEmbeddingCache.get(key);

            if (existing != null) {
                return existing.clone();
            }

            queryEmbeddingCache.put(key, safeEmbedding);

            while (queryEmbeddingCache.size() > maximumCacheSize) {
                String eldestKey = queryEmbeddingCache.keySet()
                        .iterator()
                        .next();
                queryEmbeddingCache.remove(eldestKey);
            }
        }

        return safeEmbedding.clone();
    }

    private Object invokeDelegate(
            EmbeddingModel delegate,
            Method method,
            Object[] args) throws Throwable {

        try {
            return method.invoke(delegate, args);
        } catch (InvocationTargetException exception) {
            throw exception.getCause();
        }
    }

    private String buildCacheKey(String query) {
        return provider + "\u0000"
                + modelName + "\u0000"
                + modelVersion + "\u0000"
                + dimensions + "\u0000"
                + query;
    }
}