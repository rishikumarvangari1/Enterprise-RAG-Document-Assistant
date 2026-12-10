package com.enterprise.embeddingvectordatabase.collection;

import java.time.Instant;

public class DocumentCollection {

    private Long id;
    private String name;
    private String description;
    private Instant createdAt;

    public DocumentCollection() {
    }

    public DocumentCollection(Long id, String name, String description, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Instant getCreatedAt() { return createdAt; }

    public void setId(Long id) { this.id = id; }
    public void setName(String name) { this.name = name; }
    public void setDescription(String description) { this.description = description; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}