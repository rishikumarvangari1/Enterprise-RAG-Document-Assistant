package com.enterprise.embeddingvectordatabase.collection;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = DocumentCollectionController.class)
@Import(com.enterprise.embeddingvectordatabase.config.SecurityConfig.class)
class DocumentCollectionSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentCollectionService service;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private DocumentCollection sampleCollection() {
        return new DocumentCollection(1L, "Engineering", "Engineering docs", null);
    }

    @Test
    void shouldRequireAuthenticationForCollectionList() throws Exception {
        mockMvc.perform(get("/api/collections"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(service);
    }

    @Test
    void shouldAllowUserToReadCollectionList() throws Exception {
        when(service.findAll()).thenReturn(List.of(sampleCollection()));

        mockMvc.perform(get("/api/collections")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Engineering"));

        verify(service).findAll();
    }

    @Test
    void shouldAllowAdminToReadCollectionList() throws Exception {
        when(service.findAll()).thenReturn(List.of(sampleCollection()));

        mockMvc.perform(get("/api/collections")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());

        verify(service).findAll();
    }

    @Test
    void shouldAllowUserToReadCollectionById() throws Exception {
        when(service.findById(1L)).thenReturn(sampleCollection());

        mockMvc.perform(get("/api/collections/1")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Engineering"));

        verify(service).findById(1L);
    }

    @Test
    void shouldDenyUserCollectionCreation() throws Exception {
        mockMvc.perform(post("/api/collections")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Engineering","description":"Docs"}
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void shouldAllowAdminCollectionCreation() throws Exception {
        when(service.create("Engineering", "Docs"))
                .thenReturn(sampleCollection());

        mockMvc.perform(post("/api/collections")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Engineering","description":"Docs"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Engineering"));

        verify(service).create("Engineering", "Docs");
    }

    @Test
    void shouldDenyUserCollectionUpdate() throws Exception {
        mockMvc.perform(put("/api/collections/1")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Research","description":"Docs"}
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void shouldAllowAdminCollectionUpdate() throws Exception {
        when(service.update(1L, "Research", "Docs"))
                .thenReturn(new DocumentCollection(1L, "Research", "Docs", null));

        mockMvc.perform(put("/api/collections/1")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Research","description":"Docs"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Research"));

        verify(service).update(1L, "Research", "Docs");
    }

    @Test
    void shouldDenyUserCollectionDeletion() throws Exception {
        mockMvc.perform(delete("/api/collections/1")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void shouldAllowAdminCollectionDeletion() throws Exception {
        mockMvc.perform(delete("/api/collections/1")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNoContent());

        verify(service).delete(1L);
    }
}