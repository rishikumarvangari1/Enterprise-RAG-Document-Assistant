package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.rag.CitationIntegrity;
import com.enterprise.embeddingvectordatabase.rag.StructuredCitation;
import com.enterprise.embeddingvectordatabase.rag.StructuredRagResponse;
import com.enterprise.embeddingvectordatabase.service.RagService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RagControllerMockMvcTest {

    @Mock
    private RagService ragService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new RagController(ragService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void healthAndCapabilitiesReturnModuleMetadata() throws Exception {
        mockMvc.perform(get("/api/rag/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.module").value("module-3-ai-rag-answer-generation"))
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/rag/capabilities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.promptTemplates[2]").value("prompts/rag-followup.st"))
                .andExpect(jsonPath("$.sseEvents[2]").value("integrity"));
    }

    @Test
    void structuredEndpointSerializesCitationsAndIntegrity() throws Exception {
        StructuredRagResponse response = new StructuredRagResponse(
                true,
                "What is the SLA?",
                "Uptime is 99.9% [S1].",
                true,
                0.94,
                1,
                List.of(new StructuredCitation("S1", "doc-1", "sla.pdf", "Uptime is 99.9%", 0, 0.96)),
                new CitationIntegrity("VALID", 1, List.of("S1"), List.of(), List.of()),
                Instant.now()
        );
        when(ragService.askStructured("What is the SLA?", 5, 0.0, null, null))
                .thenReturn(response);

        mockMvc.perform(post("/api/rag/structured")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the SLA?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.foundInContext").value(true))
                .andExpect(jsonPath("$.confidenceScore").value(0.94))
                .andExpect(jsonPath("$.citations[0].sourceId").value("S1"))
                .andExpect(jsonPath("$.citationIntegrity.status").value("VALID"));
    }

    @Test
    void validateCitationsEndpointEvaluatesSourcesOverHttp() throws Exception {
        when(ragService.validateCitations("Approved [S1].", List.of("S1")))
                .thenReturn(new CitationIntegrity("VALID", 1, List.of("S1"), List.of(), List.of()));

        mockMvc.perform(post("/api/rag/validate-citations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answer\":\"Approved [S1].\",\"availableSourceIds\":[\"S1\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALID"))
                .andExpect(jsonPath("$.citedSourceIds[0]").value("S1"));
    }

    @Test
    void invalidThresholdMapsToBadRequest() throws Exception {
        mockMvc.perform(post("/api/rag/structured")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Test\",\"similarityThreshold\":2.5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("similarityThreshold must be between 0.0 and 1.0"));
    }
}
