package com.enterprise.embeddingvectordatabase.service;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentProcessingResourceStabilityTest {

    @Test
    void shouldProcessRepeatedLargeDocumentsAndReportResourceUsage() throws Exception {
        DocumentProcessingService service = new DocumentProcessingService();

        String content = "Enterprise RAG repeated resource stability document. "
                .repeat(30_000);
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);

        assertTrue(bytes.length < 10 * 1024 * 1024);

        MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        List<GarbageCollectorMXBean> collectors =
                ManagementFactory.getGarbageCollectorMXBeans();

        long gcCountBefore = totalGcCount(collectors);
        long gcTimeBefore = totalGcTime(collectors);

        requestGcAndPause();

        long initialHeap = memory.getHeapMemoryUsage().getUsed();
        long peakHeap = initialHeap;
        long peakPostGcHeap = initialHeap;

        long initialCpu = threads.isCurrentThreadCpuTimeSupported()
                && threads.isThreadCpuTimeEnabled()
                        ? threads.getCurrentThreadCpuTime() : -1L;

        long totalChunks = 0;
        long started = System.nanoTime();

        for (int iteration = 1; iteration <= 10; iteration++) {
            totalChunks += processOneDocument(service, bytes, iteration);

            peakHeap = Math.max(
                    peakHeap,
                    memory.getHeapMemoryUsage().getUsed());

            if (iteration % 2 == 0) {
                requestGcAndPause();
                long postGcHeap = memory.getHeapMemoryUsage().getUsed();
                peakPostGcHeap = Math.max(peakPostGcHeap, postGcHeap);

                System.out.println(
                        "RESOURCE_GC_CHECK iteration=" + iteration
                        + " post_gc_heap_mb=" + postGcHeap / 1024 / 1024);
            }
        }

        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - started);

        long finalHeap = memory.getHeapMemoryUsage().getUsed();
        long finalCpu = initialCpu >= 0
                ? threads.getCurrentThreadCpuTime() : -1L;

        long cpuMs = initialCpu >= 0
                ? TimeUnit.NANOSECONDS.toMillis(finalCpu - initialCpu)
                : -1L;

        long gcCountAfter = totalGcCount(collectors);
        long gcTimeAfter = totalGcTime(collectors);

        System.out.println(
                "DOCUMENT_RESOURCE_STABILITY"
                + " iterations=10"
                + " bytes_each=" + bytes.length
                + " total_chunks=" + totalChunks
                + " elapsed_ms=" + elapsedMs
                + " cpu_ms=" + cpuMs
                + " heap_before_mb=" + initialHeap / 1024 / 1024
                + " peak_heap_mb=" + peakHeap / 1024 / 1024
                + " peak_post_gc_heap_mb=" + peakPostGcHeap / 1024 / 1024
                + " heap_after_mb=" + finalHeap / 1024 / 1024
                + " gc_count_delta=" + difference(gcCountBefore, gcCountAfter)
                + " gc_time_ms_delta=" + difference(gcTimeBefore, gcTimeAfter)
                + " max_heap_mb="
                + memory.getHeapMemoryUsage().getMax() / 1024 / 1024);
    }

    private static int processOneDocument(
            DocumentProcessingService service,
            byte[] bytes,
            int iteration) throws java.io.IOException {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "stability-" + iteration + ".txt",
                "text/plain",
                bytes);

        int chunks = service.processFile(file).size();

        assertTrue(chunks > 0,
                "Every repeated document must produce chunks");

        return chunks;
    }

    private static void requestGcAndPause() throws InterruptedException {
        System.gc();
        Thread.sleep(150);
    }

    private static long totalGcCount(List<GarbageCollectorMXBean> collectors) {
        return collectors.stream()
                .mapToLong(GarbageCollectorMXBean::getCollectionCount)
                .filter(value -> value >= 0)
                .sum();
    }

    private static long totalGcTime(List<GarbageCollectorMXBean> collectors) {
        return collectors.stream()
                .mapToLong(GarbageCollectorMXBean::getCollectionTime)
                .filter(value -> value >= 0)
                .sum();
    }

    private static long difference(long before, long after) {
        return before >= 0 && after >= 0 ? after - before : -1L;
    }
}