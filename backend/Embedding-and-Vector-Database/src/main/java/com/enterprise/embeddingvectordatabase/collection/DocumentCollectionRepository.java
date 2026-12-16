package com.enterprise.embeddingvectordatabase.collection;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class DocumentCollectionRepository {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<DocumentCollection> rowMapper = (rs, rowNum) -> {
        Timestamp timestamp = rs.getTimestamp("created_at");

        return new DocumentCollection(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("description"),
                timestamp != null ? timestamp.toInstant() : null
        );
    };

    public DocumentCollectionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;

        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS document_collections (
                    id BIGSERIAL PRIMARY KEY,
                    name VARCHAR(120) NOT NULL,
                    description VARCHAR(500),
                    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """);

        jdbcTemplate.execute("""
                CREATE UNIQUE INDEX IF NOT EXISTS
                idx_document_collections_name_lower
                ON document_collections (LOWER(name))
                """);
    }

    public List<DocumentCollection> findAll() {
        return jdbcTemplate.query(
                """
                SELECT id, name, description, created_at
                FROM document_collections
                ORDER BY id
                """,
                rowMapper
        );
    }

    public Optional<DocumentCollection> findById(Long id) {
        List<DocumentCollection> results = jdbcTemplate.query(
                """
                SELECT id, name, description, created_at
                FROM document_collections
                WHERE id = ?
                """,
                rowMapper,
                id
        );

        return results.stream().findFirst();
    }

    public boolean existsByNameIgnoreCase(String name) {
        Boolean exists = jdbcTemplate.queryForObject(
                """
                SELECT EXISTS (
                    SELECT 1
                    FROM document_collections
                    WHERE LOWER(name) = LOWER(?)
                )
                """,
                Boolean.class,
                name
        );

        return Boolean.TRUE.equals(exists);
    }

    public DocumentCollection save(DocumentCollection collection) {
        if (collection.getId() == null) {
            return jdbcTemplate.queryForObject(
                    """
                    INSERT INTO document_collections (name, description)
                    VALUES (?, ?)
                    RETURNING id, name, description, created_at
                    """,
                    rowMapper,
                    collection.getName(),
                    collection.getDescription()
            );
        }

        return jdbcTemplate.queryForObject(
                """
                UPDATE document_collections
                SET name = ?, description = ?
                WHERE id = ?
                RETURNING id, name, description, created_at
                """,
                rowMapper,
                collection.getName(),
                collection.getDescription(),
                collection.getId()
        );
    }

    public void delete(DocumentCollection collection) {
        jdbcTemplate.update(
                "DELETE FROM document_collections WHERE id = ?",
                collection.getId()
        );
    }
}