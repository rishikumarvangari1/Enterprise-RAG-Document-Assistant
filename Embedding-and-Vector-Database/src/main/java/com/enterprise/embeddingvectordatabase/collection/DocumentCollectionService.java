package com.enterprise.embeddingvectordatabase.collection;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DocumentCollectionService {

    private final DocumentCollectionRepository repository;

    public DocumentCollectionService(DocumentCollectionRepository repository) {
        this.repository = repository;
    }

    public List<DocumentCollection> findAll() {
        return repository.findAll();
    }

    public DocumentCollection findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Collection not found: " + id));
    }

    @Transactional
    public DocumentCollection create(String name, String description) {
        String normalized = validateName(name);

        if (repository.existsByNameIgnoreCase(normalized)) {
            throw new IllegalArgumentException("Collection already exists");
        }

        DocumentCollection collection = new DocumentCollection();
        collection.setName(normalized);
        collection.setDescription(description);

        return repository.save(collection);
    }

    @Transactional
    public DocumentCollection update(Long id, String name, String description) {
        DocumentCollection collection = findById(id);
        String normalized = validateName(name);

        if (!collection.getName().equalsIgnoreCase(normalized)
                && repository.existsByNameIgnoreCase(normalized)) {
            throw new IllegalArgumentException("Collection name already exists");
        }

        if (!collection.getName().equalsIgnoreCase(normalized)) {
            collection.setName(normalized);
        }
        collection.setDescription(description);

        return repository.save(collection);
    }

    @Transactional
    public void delete(Long id) {
        // Registry deletion only. Vector documents are not deleted here.
        repository.delete(findById(id));
    }

    private String validateName(String name) {
        if (name == null || name.isBlank() || name.trim().length() > 120) {
            throw new IllegalArgumentException(
                    "Collection name is required (max 120 characters)");
        }

        return name.trim();
    }
}