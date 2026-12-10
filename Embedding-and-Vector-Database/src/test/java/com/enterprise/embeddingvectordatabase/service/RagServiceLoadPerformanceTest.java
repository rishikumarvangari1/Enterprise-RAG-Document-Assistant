package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.collection.DocumentCollectionService;
import com.enterprise.embeddingvectordatabase.monitoring.RetrievalMetrics;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RagServiceLoadPerformanceTest {

    @Test
    void shouldMeasureRagLatencyAndThroughputUnderConcurrentSyntheticLoad()
            throws Exception {

        int workers = 10;
        int requestsPerWorker = 100;
        int warmupRequests = 25;
        int expectedRequests = workers * requestsPerWorker;

        VectorStoreService vectorStore = mock(VectorStoreService.class);
        ChatModel chatModel = mock(ChatModel.class);
        DocumentCollectionService collectionService =
                mock(DocumentCollectionService.class);
        RerankingService rerankingService = mock(RerankingService.class);
        MmrRetrievalService mmrService = mock(MmrRetrievalService.class);
        SemanticDuplicateFilteringService dedupService =
                mock(SemanticDuplicateFilteringService.class);

        RetrievalMetrics metrics = new RetrievalMetrics();

        RagService service = new RagService(
                vectorStore,
                chatModel,
                collectionService,
                rerankingService,
                mmrService,
                dedupService,
                metrics
        );

        when(vectorStore.searchSimilarText(anyString(), anyInt(), anyDouble()))
                .thenReturn(List.of(
                        new Document(
                                "load-test-document",
                                "Spring AI supports retrieval augmented generation.",
                                Map.of("source", "synthetic-load-test.txt")
                        )
                ));

        when(rerankingService.rerank(anyString(), anyList(), anyInt()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(
                        new Generation(
                                new AssistantMessage("Synthetic grounded answer.")
                        )
                ))
        );

        for (int i = 0; i < warmupRequests; i++) {
            var response = service.askQuestion("Synthetic load test question", 1, 0.0);
            assertTrue(response.success());
        }

        ExecutorService executor = Executors.newFixedThreadPool(workers);
        CountDownLatch startGate = new CountDownLatch(1);
        ConcurrentLinkedQueue<Long> latencyNanos = new ConcurrentLinkedQueue<>();
        AtomicInteger completed = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        long benchmarkStarted = System.nanoTime();

        try {
            for (int worker = 0; worker < workers; worker++) {
                futures.add(executor.submit(() -> {
                    startGate.await();

                    for (int request = 0; request < requestsPerWorker; request++) {
                        long started = System.nanoTime();

                        var response = service.askQuestion(
                                "Synthetic load test question",
                                1,
                                0.0
                        );

                        long elapsed = System.nanoTime() - started;

                        if (!response.success()
                                || !"Synthetic grounded answer.".equals(response.answer())) {
                            throw new AssertionError("Unexpected RAG response.");
                        }

                        latencyNanos.add(elapsed);
                        completed.incrementAndGet();
                    }

                    return null;
                }));
            }

            startGate.countDown();

            for (Future<?> future : futures) {
                future.get(120, TimeUnit.SECONDS);
            }
        } finally {
            startGate.countDown();
            executor.shutdownNow();
            executor.awaitTermination(10, TimeUnit.SECONDS);
        }

        long totalElapsed = System.nanoTime() - benchmarkStarted;

        assertEquals(expectedRequests, completed.get());
        assertEquals(expectedRequests, latencyNanos.size());

        List<Long> sorted = new ArrayList<>(latencyNanos);
        Collections.sort(sorted);

        double averageMs = sorted.stream()
                .mapToLong(Long::longValue)
                .average()
                .orElseThrow() / 1_000_000.0;

        double p50Ms = percentile(sorted, 0.50);
        double p95Ms = percentile(sorted, 0.95);
        double p99Ms = percentile(sorted, 0.99);
        double maxMs = sorted.get(sorted.size() - 1) / 1_000_000.0;
        double throughput = completed.get() / (totalElapsed / 1_000_000_000.0);

        assertTrue(Double.isFinite(p95Ms));
        assertTrue(Double.isFinite(throughput));
        assertTrue(throughput > 0);

        System.out.printf(
                Locale.ROOT,
                "%nRAG_LOAD_RESULT requests=%d workers=%d duration_seconds=%.3f throughput_rps=%.2f average_ms=%.3f p50_ms=%.3f p95_ms=%.3f p99_ms=%.3f max_ms=%.3f%n",
                completed.get(),
                workers,
                totalElapsed / 1_000_000_000.0,
                throughput,
                averageMs,
                p50Ms,
                p95Ms,
                p99Ms,
                maxMs
        );
    }

    private static double percentile(List<Long> sorted, double percentile) {
        int index = (int) Math.ceil(percentile * sorted.size()) - 1;
        index = Math.max(0, Math.min(index, sorted.size() - 1));
        return sorted.get(index) / 1_000_000.0;
    }
}