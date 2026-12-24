package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.monitoring.RetrievalMetrics;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RetrievalMetricsControllerTest {

    @Test
    void shouldReturnRetrievalMetricsSnapshot() throws Exception {
        RetrievalMetrics metrics = new RetrievalMetrics();

        RetrievalMetrics.Tracker tracker = metrics.startRequest();
        tracker.recordStage("vectorSearch", 2_000_000L, 10, 5);
        tracker.complete(true);

        RetrievalMetricsController controller =
                new RetrievalMetricsController(metrics);

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        mockMvc.perform(get("/api/monitoring/retrieval"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRequests").value(1))
                .andExpect(jsonPath("$.successfulRequests").value(1))
                .andExpect(jsonPath("$.failedRequests").value(0))
                .andExpect(jsonPath("$.stages.vectorSearch.calls").value(1))
                .andExpect(jsonPath("$.stages.vectorSearch.inputDocuments").value(10))
                .andExpect(jsonPath("$.stages.vectorSearch.outputDocuments").value(5));
    }
}
