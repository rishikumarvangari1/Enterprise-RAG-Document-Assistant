package com.enterprise.embeddingvectordatabase.collection;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentCollectionRepositoryTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private java.sql.ResultSet resultSet;

    private DocumentCollectionRepository repository;

    @BeforeEach
    void setUp() {
        repository = new DocumentCollectionRepository(jdbcTemplate);
    }

    @Test
    void shouldCreateCollectionTableAndUniqueIndex() {
        verify(jdbcTemplate, times(2)).execute(anyString());
    }

    @Test
    void shouldReturnAllCollections() throws Exception {
        when(resultSet.getTimestamp("created_at")).thenReturn(null);
        when(resultSet.getLong("id")).thenReturn(1L);
        when(resultSet.getString("name")).thenReturn("Engineering");
        when(resultSet.getString("description")).thenReturn("Engineering documents");

        when(jdbcTemplate.query(anyString(), any(RowMapper.class)))
                .thenAnswer(invocation -> {
                    RowMapper<DocumentCollection> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        List<DocumentCollection> result = repository.findAll();

        assertEquals(1, result.size());
        assertEquals("Engineering", result.get(0).getName());
        assertEquals("Engineering documents", result.get(0).getDescription());
        assertNull(result.get(0).getCreatedAt());
    }

    @Test
    void shouldFindCollectionByIdAndMapTimestamp() throws Exception {
        Instant createdAt = Instant.parse("2026-01-01T10:00:00Z");

        when(resultSet.getTimestamp("created_at"))
                .thenReturn(Timestamp.from(createdAt));
        when(resultSet.getLong("id")).thenReturn(5L);
        when(resultSet.getString("name")).thenReturn("Research");
        when(resultSet.getString("description")).thenReturn("Research documents");

        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(5L)))
                .thenAnswer(invocation -> {
                    RowMapper<DocumentCollection> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        DocumentCollection result = repository.findById(5L).orElseThrow();

        assertEquals(5L, result.getId());
        assertEquals("Research", result.getName());
        assertEquals("Research documents", result.getDescription());
        assertEquals(createdAt, result.getCreatedAt());
    }

    @Test
    void shouldReturnEmptyWhenCollectionDoesNotExist() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(99L)))
                .thenReturn(List.of());

        assertTrue(repository.findById(99L).isEmpty());
    }

    @Test
    void shouldReturnTrueWhenCollectionNameExists() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Boolean.class), eq("Engineering")))
                .thenReturn(true);

        assertTrue(repository.existsByNameIgnoreCase("Engineering"));
    }

    @Test
    void shouldReturnFalseWhenCollectionNameDoesNotExist() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Boolean.class), eq("Unknown")))
                .thenReturn(false);

        assertFalse(repository.existsByNameIgnoreCase("Unknown"));
    }

    @Test
    void shouldReturnFalseWhenExistenceResultIsNull() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Boolean.class), eq("Unknown")))
                .thenReturn(null);

        assertFalse(repository.existsByNameIgnoreCase("Unknown"));
    }

    @Test
    void shouldInsertNewCollection() {
        DocumentCollection collection =
                new DocumentCollection(null, "New Collection", "New description", null);

        when(jdbcTemplate.queryForObject(
                anyString(),
                any(RowMapper.class),
                eq("New Collection"),
                eq("New description")
        )).thenReturn(collection);

        DocumentCollection result = repository.save(collection);

        assertSame(collection, result);
        verify(jdbcTemplate).queryForObject(
                contains("INSERT INTO document_collections"),
                any(RowMapper.class),
                eq("New Collection"),
                eq("New description")
        );
    }

    @Test
    void shouldUpdateExistingCollection() {
        DocumentCollection collection =
                new DocumentCollection(10L, "Updated Collection", "Updated description", null);

        when(jdbcTemplate.queryForObject(
                anyString(),
                any(RowMapper.class),
                eq("Updated Collection"),
                eq("Updated description"),
                eq(10L)
        )).thenReturn(collection);

        DocumentCollection result = repository.save(collection);

        assertSame(collection, result);
        verify(jdbcTemplate).queryForObject(
                contains("UPDATE document_collections"),
                any(RowMapper.class),
                eq("Updated Collection"),
                eq("Updated description"),
                eq(10L)
        );
    }

    @Test
    void shouldDeleteCollection() {
        DocumentCollection collection =
                new DocumentCollection(10L, "Old Collection", "Old description", null);

        when(jdbcTemplate.update(anyString(), eq(10L))).thenReturn(1);

        repository.delete(collection);

        verify(jdbcTemplate).update(
                contains("DELETE FROM document_collections"),
                eq(10L)
        );
    }
}