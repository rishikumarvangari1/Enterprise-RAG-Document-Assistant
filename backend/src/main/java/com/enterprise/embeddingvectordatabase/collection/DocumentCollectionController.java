package com.enterprise.embeddingvectordatabase.collection;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/collections")
public class DocumentCollectionController {

    private final DocumentCollectionService service;

    public DocumentCollectionController(DocumentCollectionService service) {
        this.service = service;
    }

    @GetMapping
    public List<DocumentCollection> list() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public DocumentCollection get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentCollection create(@RequestBody Map<String, String> body) {
        if (body == null) {
            throw new IllegalArgumentException("Request body cannot be empty");
        }
        return service.create(body.get("name"), body.get("description"));
    }

    @PutMapping("/{id}")
    public DocumentCollection update(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        if (body == null) {
            throw new IllegalArgumentException("Request body cannot be empty");
        }
        return service.update(id, body.get("name"), body.get("description"));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}