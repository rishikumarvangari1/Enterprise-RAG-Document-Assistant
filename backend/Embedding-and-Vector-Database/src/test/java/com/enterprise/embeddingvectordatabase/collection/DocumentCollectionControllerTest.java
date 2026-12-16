package com.enterprise.embeddingvectordatabase.collection;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class DocumentCollectionControllerTest {

    @Mock
    private DocumentCollectionService service;

    @InjectMocks
    private DocumentCollectionController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void shouldListCollections() throws Exception {
        when(service.findAll()).thenReturn(List.of(
                new DocumentCollection(1L, "Engineering", "Engineering docs", null)
        ));

        mockMvc.perform(get("/api/collections"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("Engineering"));

        verify(service).findAll();
    }

    @Test
    void shouldGetCollectionById() throws Exception {
        when(service.findById(1L)).thenReturn(
                new DocumentCollection(1L, "Engineering", "Engineering docs", null)
        );

        mockMvc.perform(get("/api/collections/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Engineering"));

        verify(service).findById(1L);
    }

    @Test
    void shouldCreateCollection() throws Exception {
        when(service.create("Engineering", "Engineering docs")).thenReturn(
                new DocumentCollection(1L, "Engineering", "Engineering docs", null)
        );

        mockMvc.perform(post("/api/collections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Engineering",
                                  "description": "Engineering docs"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Engineering"));

        verify(service).create("Engineering", "Engineering docs");
    }

    @Test
    void shouldUpdateCollection() throws Exception {
        when(service.update(1L, "Research", "Research docs")).thenReturn(
                new DocumentCollection(1L, "Research", "Research docs", null)
        );

        mockMvc.perform(put("/api/collections/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Research",
                                  "description": "Research docs"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Research"))
                .andExpect(jsonPath("$.description").value("Research docs"));

        verify(service).update(1L, "Research", "Research docs");
    }

    @Test
    void shouldDeleteCollectionRegistryEntry() throws Exception {
        mockMvc.perform(delete("/api/collections/1"))
                .andExpect(status().isNoContent());

        verify(service).delete(1L);
    }
}