package com.enterprise.embeddingvectordatabase.service;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentProcessingResourceStressTest {

    @Test
    void shouldProcessTwoLargeTextFilesConcurrentlyAndReportHeapUsage() throws Exception {
        DocumentProcessingService service = new DocumentProcessingService();

        String content = "Enterprise RAG resource stress document. ".repeat(40_000);
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);

        assertTrue(bytes.length < 10 * 1024 * 1024,
                "Each test file must remain below the 10 MB upload limit");

        MockMultipartFile first = new MockMultipartFile(
                "file", "stress-one.txt", "text/plain", bytes);
        MockMultipartFile second = new MockMultipartFile(
                "file", "stress-two.txt", "text/plain", bytes);

        MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();

        boolean workerCpuSupported = threads.isThreadCpuTimeSupported()
                && threads.isThreadCpuTimeEnabled();

        com.sun.management.OperatingSystemMXBean os =
                ManagementFactory.getOperatingSystemMXBean()
                        instanceof com.sun.management.OperatingSystemMXBean bean
                                ? bean : null;

        long processCpuBefore = os != null ? os.getProcessCpuTime() : -1L;
        AtomicLong workerCpuNanos = new AtomicLong();

        long heapBefore = memory.getHeapMemoryUsage().getUsed();
        AtomicLong peakHeap = new AtomicLong(heapBefore);

        ScheduledExecutorService sampler = Executors.newSingleThreadScheduledExecutor();
        ExecutorService workers = Executors.newFixedThreadPool(2);
        CountDownLatch startGate = new CountDownLatch(1);

        sampler.scheduleAtFixedRate(
                () -> peakHeap.accumulateAndGet(
                        memory.getHeapMemoryUsage().getUsed(), Math::max),
                0, 10, TimeUnit.MILLISECONDS);

        long started = System.nanoTime();

        try {
            Future<Integer> firstResult = workers.submit(
                    () -> processWithCpuMeasurement(
                            service, first, startGate, threads,
                            workerCpuSupported, workerCpuNanos));

            Future<Integer> secondResult = workers.submit(
                    () -> processWithCpuMeasurement(
                            service, second, startGate, threads,
                            workerCpuSupported, workerCpuNanos));

            startGate.countDown();

            int firstChunks = firstResult.get(90, TimeUnit.SECONDS);
            int secondChunks = secondResult.get(90, TimeUnit.SECONDS);

            long elapsedNanos = System.nanoTime() - started;
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(elapsedNanos);
            long processCpuAfter = os != null ? os.getProcessCpuTime() : -1L;
            long processCpuNanos = processCpuBefore >= 0 && processCpuAfter >= 0
                    ? processCpuAfter - processCpuBefore : -1L;

            long heapAfter = memory.getHeapMemoryUsage().getUsed();

            assertTrue(firstChunks > 0 && secondChunks > 0,
                    "Both files should produce document chunks");

            double processCpuCores = processCpuNanos >= 0 && elapsedNanos > 0
                    ? (double) processCpuNanos / elapsedNanos : -1.0;

            System.out.println(
                    "DOCUMENT_RESOURCE_STRESS"
                    + " files=2"
                    + " bytes_each=" + bytes.length
                    + " chunks_first=" + firstChunks
                    + " chunks_second=" + secondChunks
                    + " elapsed_ms=" + elapsedMs
                    + " worker_cpu_ms=" + TimeUnit.NANOSECONDS.toMillis(
                            workerCpuNanos.get())
                    + " process_cpu_ms=" + (processCpuNanos >= 0
                            ? TimeUnit.NANOSECONDS.toMillis(processCpuNanos) : -1L)
                    + " process_cpu_cores_avg=" + processCpuCores
                    + " available_processors=" + Runtime.getRuntime().availableProcessors()
                    + " heap_before_mb=" + heapBefore / 1024 / 1024
                    + " peak_sampled_heap_mb=" + peakHeap.get() / 1024 / 1024
                    + " heap_after_mb=" + heapAfter / 1024 / 1024
                    + " max_heap_mb=" + memory.getHeapMemoryUsage().getMax()
                            / 1024 / 1024);
        } finally {
            startGate.countDown();
            workers.shutdownNow();
            sampler.shutdownNow();
        }
    }

    private static int processWithCpuMeasurement(
            DocumentProcessingService service,
            MockMultipartFile file,
            CountDownLatch startGate,
            ThreadMXBean threads,
            boolean cpuSupported,
            AtomicLong workerCpuNanos) throws Exception {

        startGate.await();

        long threadId = Thread.currentThread().getId();
        long cpuBefore = cpuSupported ? threads.getThreadCpuTime(threadId) : -1L;

        int chunks = service.processFile(file).size();

        long cpuAfter = cpuSupported ? threads.getThreadCpuTime(threadId) : -1L;

        if (cpuBefore >= 0 && cpuAfter >= cpuBefore) {
            workerCpuNanos.addAndGet(cpuAfter - cpuBefore);
        }

        return chunks;
    }
}