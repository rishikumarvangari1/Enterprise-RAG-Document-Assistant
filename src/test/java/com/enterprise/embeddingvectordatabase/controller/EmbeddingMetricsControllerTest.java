package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.monitoring.EmbeddingMetrics;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EmbeddingMetricsControllerTest {

    @Test
    void shouldReturnRecordedEmbeddingMetrics() throws Exception {
        EmbeddingMetrics metrics = new EmbeddingMetrics();
        metrics.recordSuccess(5_000_000L, 3, true, 3, 1);
        metrics.recordFailure(2_000_000L, false, 1, 0);

        EmbeddingMetricsController controller = new EmbeddingMetricsController(metrics);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        mockMvc.perform(get("/api/monitoring/embeddings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRequests").value(2))
                .andExpect(jsonPath("$.successfulRequests").value(1))
                .andExpect(jsonPath("$.failedRequests").value(1))
                .andExpect(jsonPath("$.generatedVectors").value(3))
                .andExpect(jsonPath("$.batchRequests").value(1))
                .andExpect(jsonPath("$.requestedBatchItems").value(3))
                .andExpect(jsonPath("$.cacheHits").value(1))
                .andExpect(jsonPath("$.totalDurationNanos").value(7_000_000L))
                .andExpect(jsonPath("$.maximumDurationNanos").value(5_000_000L));
    }
}
