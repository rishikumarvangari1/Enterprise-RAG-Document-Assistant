package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.config.SecurityConfig;
import com.enterprise.embeddingvectordatabase.monitoring.HealthResponse;
import com.enterprise.embeddingvectordatabase.monitoring.MonitoringResponse;
import com.enterprise.embeddingvectordatabase.service.MonitoringService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = MonitoringController.class)
@ContextConfiguration(classes = MonitoringController.class)
@Import(SecurityConfig.class)
class MonitoringControllerSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MonitoringService monitoringService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private MonitoringResponse sampleDiagnostics() {
        return new MonitoringResponse(
                "UP",
                "UP",
                "AVAILABLE",
                "enterprise_rag",
                102400L,
                10L,
                768,
                768,
                Instant.parse("2026-12-08T00:00:00Z"),
                "Database and vector store are operating normally."
        );
    }

    @Test
    void shouldExposeOnlyMinimalFieldsOnPublicHealthEndpoint() throws Exception {
        when(monitoringService.getHealth()).thenReturn(
                new HealthResponse("UP", Instant.parse("2026-12-08T00:00:00Z"))
        );

        mockMvc.perform(get("/api/monitoring/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.checkedAt").exists())
                .andExpect(jsonPath("$.databaseStatus").doesNotExist())
                .andExpect(jsonPath("$.vectorTableStatus").doesNotExist())
                .andExpect(jsonPath("$.databaseName").doesNotExist())
                .andExpect(jsonPath("$.databaseSizeBytes").doesNotExist())
                .andExpect(jsonPath("$.documentCount").doesNotExist())
                .andExpect(jsonPath("$.configuredDimensions").doesNotExist())
                .andExpect(jsonPath("$.actualDimensions").doesNotExist())
                .andExpect(jsonPath("$.message").doesNotExist());

        verify(monitoringService).getHealth();
        verify(monitoringService, never()).getDiagnostics();
    }

    @Test
    void shouldRejectUnauthenticatedDiagnosticsRequest() throws Exception {
        mockMvc.perform(get("/api/monitoring/diagnostics"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(monitoringService);
    }

    @Test
    void shouldDenyUserAccessToDetailedDiagnostics() throws Exception {
        mockMvc.perform(get("/api/monitoring/diagnostics")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());

        verifyNoInteractions(monitoringService);
    }

    @Test
    void shouldAllowAdminToReadCompleteDiagnostics() throws Exception {
        when(monitoringService.getDiagnostics()).thenReturn(sampleDiagnostics());

        mockMvc.perform(get("/api/monitoring/diagnostics")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.databaseStatus").value("UP"))
                .andExpect(jsonPath("$.vectorTableStatus").value("AVAILABLE"))
                .andExpect(jsonPath("$.databaseName").value("enterprise_rag"))
                .andExpect(jsonPath("$.databaseSizeBytes").value(102400))
                .andExpect(jsonPath("$.documentCount").value(10))
                .andExpect(jsonPath("$.configuredDimensions").value(768))
                .andExpect(jsonPath("$.actualDimensions").value(768))
                .andExpect(jsonPath("$.message").exists());

        verify(monitoringService).getDiagnostics();
    }
}