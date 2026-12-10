package com.enterprise.embeddingvectordatabase.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@WebMvcTest(controllers = SecurityFilterChainTestController.class)
@Import(SecurityConfig.class)
class SecurityFilterChainTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void shouldAllowPublicRegistrationPost() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(content().string("registration-public"));
    }

    @Test
    void shouldAllowPublicLoginPost() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(content().string("login-public"));
    }

    @Test
    void shouldRejectOtherAuthenticationRoutesWithoutToken() throws Exception {
        mockMvc.perform(get("/api/auth/test-probe"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldAllowPublicHealthEndpoint() throws Exception {
        mockMvc.perform(get("/api/monitoring/health"))
                .andExpect(status().isOk())
                .andExpect(content().string("healthy"));
    }

    @Test
    void shouldRejectInvalidJwtWithUnauthorized() throws Exception {
        when(jwtDecoder.decode(anyString()))
                .thenThrow(new BadJwtException("Invalid JWT"));

        mockMvc.perform(get("/api/protected/test-probe")
                        .header("Authorization", "Bearer not-a-valid-jwt"))
                .andExpect(status().isUnauthorized());
    }
    @Test
    void shouldProtectActualDocumentUploadAndRagEndpoints() throws Exception {
        var uploadRequest = org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .multipart("/api/documents/upload")
                .file(new org.springframework.mock.web.MockMultipartFile(
                        "file", "test.txt", "text/plain", "test".getBytes()));

        mockMvc.perform(uploadRequest)
                .andExpect(status().isUnauthorized());

        var authenticatedUpload = org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .multipart("/api/documents/upload")
                .file(new org.springframework.mock.web.MockMultipartFile(
                        "file", "test.txt", "text/plain", "test".getBytes()))
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")));

        mockMvc.perform(authenticatedUpload)
                .andExpect(status().isOk())
                .andExpect(content().string("upload-protected"));

        mockMvc.perform(post("/api/rag/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/rag/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(content().string("rag-protected"));
    }

    @Test
    void shouldProtectAllActualMonitoringMetricEndpointsForAdmins() throws Exception {
        String[] paths = {
                "/api/monitoring/embeddings",
                "/api/monitoring/retrieval",
                "/api/monitoring/vector-index-performance",
                "/api/monitoring/vector-integrity"
        };

        for (String path : paths) {
            mockMvc.perform(get(path)
                            .with(jwt().authorities(
                                    new SimpleGrantedAuthority("ROLE_USER"))))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get(path)
                            .with(jwt().authorities(
                                    new SimpleGrantedAuthority("ROLE_ADMIN"))))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void shouldIgnoreSessionAuthenticationWhenStateless() throws Exception {
        var session = new org.springframework.mock.web.MockHttpSession();

        var context = org.springframework.security.core.context.SecurityContextHolder
                .createEmptyContext();

        context.setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "session-admin",
                        "not-used",
                        java.util.List.of(
                                new SimpleGrantedAuthority("ROLE_ADMIN"))));

        session.setAttribute(
                org.springframework.security.web.context.HttpSessionSecurityContextRepository
                        .SPRING_SECURITY_CONTEXT_KEY,
                context);

        mockMvc.perform(get("/api/protected/test-probe")
                        .session(session))
                .andExpect(status().isUnauthorized());
    }
    @Test
    void shouldRejectUnauthenticatedProtectedRequest() throws Exception {
        mockMvc.perform(get("/api/protected/test-probe"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldAllowAuthenticatedUserProtectedRequest() throws Exception {
        mockMvc.perform(get("/api/protected/test-probe")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(content().string("protected"));
    }

    @Test
    void shouldAllowUserDocumentCollectionRead() throws Exception {
        mockMvc.perform(get("/api/collections/test")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk());
    }

    @Test
    void shouldDenyUserCollectionCreate() throws Exception {
        mockMvc.perform(post("/api/collections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminCollectionCreate() throws Exception {
        mockMvc.perform(post("/api/collections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(content().string("collection-created"));
    }

    @Test
    void shouldDenyUserCollectionUpdate() throws Exception {
        mockMvc.perform(put("/api/collections/test")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminCollectionUpdate() throws Exception {
        mockMvc.perform(put("/api/collections/test")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    @Test
    void shouldDenyUserCollectionDelete() throws Exception {
        mockMvc.perform(delete("/api/collections/test")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminCollectionDelete() throws Exception {
        mockMvc.perform(delete("/api/collections/test")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    @Test
    void shouldRequireAuthenticationForEmbeddingPostOperations() throws Exception {
        String[] paths = {
                "/api/embeddings/generate",
                "/api/embeddings/store",
                "/api/embeddings/search",
                "/api/embeddings/hybrid-search",
                "/api/embeddings/check-duplicates"
        };

        for (String path : paths) {
            mockMvc.perform(post(path)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(post(path)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}")
                            .with(jwt().authorities(
                                    new SimpleGrantedAuthority("ROLE_USER"))))
                    .andExpect(status().isOk());

            mockMvc.perform(post(path)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}")
                            .with(jwt().authorities(
                                    new SimpleGrantedAuthority("ROLE_ADMIN"))))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void shouldRestrictEmbeddingUpdateToAdmins() throws Exception {
        mockMvc.perform(put("/api/embeddings/test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/embeddings/test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    @Test
    void shouldRestrictCollectionEmbeddingDeletionToAdmins() throws Exception {
        mockMvc.perform(delete("/api/embeddings/collection/7")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/embeddings/collection/7")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }
    @Test
void shouldDenyUserEmbeddingDelete() throws Exception {
        mockMvc.perform(delete("/api/embeddings/test")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminEmbeddingDelete() throws Exception {
        mockMvc.perform(delete("/api/embeddings/test")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    @Test
    void shouldDenyUserBatchEmbeddingDelete() throws Exception {
        mockMvc.perform(post("/api/embeddings/delete-batch")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminBatchEmbeddingDelete() throws Exception {
        mockMvc.perform(post("/api/embeddings/delete-batch")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    @Test
    void shouldDenyUserMonitoringDiagnostics() throws Exception {
        mockMvc.perform(get("/api/monitoring/diagnostics")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminMonitoringDiagnostics() throws Exception {
        mockMvc.perform(get("/api/monitoring/diagnostics")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    @Test
    void shouldAllowAuthenticatedPostWithoutCsrfToken() throws Exception {
        mockMvc.perform(post("/api/protected/post-probe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(content().string("post-accepted"));
    }

    @Test
    void shouldAllowCorsPreflightRequestWithoutAuthentication() throws Exception {
        mockMvc.perform(options("/api/protected/post-probe")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers",
                                "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Access-Control-Allow-Origin",
                        "http://localhost:3000"))
                .andExpect(header().exists(
                        "Access-Control-Allow-Methods"))
                .andExpect(header().exists(
                        "Access-Control-Allow-Headers"));
    }

    @Test
    void shouldRejectCorsPreflightFromUntrustedOrigin() throws Exception {
        mockMvc.perform(options("/api/protected/post-probe")
                        .header("Origin", "https://untrusted.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void shouldRejectCorsPreflightForUnsupportedMethod() throws Exception {
        mockMvc.perform(options("/api/protected/post-probe")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "PATCH"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectCorsPreflightForUnapprovedHeader() throws Exception {
        mockMvc.perform(options("/api/protected/post-probe")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers",
                                "x-unapproved-header"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldNotAllowCorsCredentials() throws Exception {
        mockMvc.perform(options("/api/protected/post-probe")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers",
                                "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
    }


    @Test
    void shouldIncludeDefaultSecurityHeaders() throws Exception {
        mockMvc.perform(get("/api/protected/test-probe")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists("X-Frame-Options"));
    }

}

@RestController
class SecurityFilterChainTestController {

    @PostMapping(
            value = "/api/auth/register",
            consumes = MediaType.APPLICATION_JSON_VALUE)
    String publicRegister() {
        return "registration-public";
    }

    @PostMapping(
            value = "/api/auth/login",
            consumes = MediaType.APPLICATION_JSON_VALUE)
    String publicLogin() {
        return "login-public";
    }

    @GetMapping("/api/auth/test-probe")
    String nonPublicAuthProbe() {
        return "not-public";
    }

    @GetMapping("/api/monitoring/health")
    String publicHealthProbe() {
        return "healthy";
    }

    @GetMapping("/api/monitoring/diagnostics")
    String diagnosticsProbe() {
        return "diagnostics";
    }

    @PostMapping(
            value = "/api/documents/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    String uploadProbe() {
        return "upload-protected";
    }

    @PostMapping(
            value = "/api/rag/ask",
            consumes = MediaType.APPLICATION_JSON_VALUE)
    String ragProbe() {
        return "rag-protected";
    }

    @GetMapping("/api/monitoring/embeddings")
    String embeddingMetricsProbe() {
        return "embedding-metrics";
    }

    @GetMapping("/api/monitoring/retrieval")
    String retrievalMetricsProbe() {
        return "retrieval-metrics";
    }

    @GetMapping("/api/monitoring/vector-index-performance")
    String vectorIndexProbe() {
        return "vector-index";
    }

    @GetMapping("/api/monitoring/vector-integrity")
    String vectorIntegrityProbe() {
        return "vector-integrity";
    }
    @GetMapping("/api/protected/test-probe")
    String protectedProbe() {
        return "protected";
    }

    @PostMapping(
            value = "/api/protected/post-probe",
            consumes = MediaType.APPLICATION_JSON_VALUE)
    String protectedPostProbe() {
        return "post-accepted";
    }

    @PostMapping("/api/collections")
    String collectionCreateProbe() {
        return "collection-created";
    }

    @GetMapping("/api/collections/test")
    String collectionReadProbe() {
        return "collection";
    }

    @PutMapping("/api/collections/test")
    String collectionUpdateProbe() {
        return "collection-updated";
    }

    @DeleteMapping("/api/collections/test")
    String collectionDeleteProbe() {
        return "collection-deleted";
    }

    @PutMapping("/api/embeddings/test")
    String embeddingUpdateProbe() {
        return "embedding-updated";
    }

    @DeleteMapping("/api/embeddings/test")
    String embeddingDeleteProbe() {
        return "embedding-deleted";
    }

        @PostMapping("/api/embeddings/generate")
    String generateEmbeddingProbe() {
        return "embedding-generated";
    }

    @PostMapping("/api/embeddings/store")
    String storeEmbeddingProbe() {
        return "embedding-stored";
    }

    @PostMapping("/api/embeddings/search")
    String searchEmbeddingProbe() {
        return "embedding-search";
    }

    @PostMapping("/api/embeddings/hybrid-search")
    String hybridSearchEmbeddingProbe() {
        return "hybrid-search";
    }

    @PostMapping("/api/embeddings/check-duplicates")
    String checkDuplicatesProbe() {
        return "duplicates-checked";
    }

    @DeleteMapping("/api/embeddings/collection/{collectionId}")
    String collectionEmbeddingDeleteProbe() {
        return "collection-embeddings-deleted";
    }
    @PostMapping("/api/embeddings/delete-batch")
String batchDeleteProbe() {
        return "batch-deleted";
    }
}
