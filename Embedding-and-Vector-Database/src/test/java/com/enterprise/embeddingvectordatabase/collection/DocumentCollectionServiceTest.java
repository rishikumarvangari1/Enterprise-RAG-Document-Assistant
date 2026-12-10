package com.enterprise.embeddingvectordatabase.collection;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentCollectionServiceTest {

    @Mock
    private DocumentCollectionRepository repository;

    @InjectMocks
    private DocumentCollectionService service;

    @Test
    void shouldFindAllCollections() {
        List<DocumentCollection> collections = List.of(
                new DocumentCollection(1L, "Engineering", "Engineering docs", null),
                new DocumentCollection(2L, "Finance", "Finance docs", null)
        );
        when(repository.findAll()).thenReturn(collections);

        assertEquals(2, service.findAll().size());
        verify(repository).findAll();
    }

    @Test
    void shouldFindCollectionById() {
        DocumentCollection collection =
                new DocumentCollection(1L, "Engineering", "Docs", null);
        when(repository.findById(1L)).thenReturn(Optional.of(collection));

        assertSame(collection, service.findById(1L));
    }

    @Test
    void shouldRejectMissingCollectionId() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.findById(999L));
    }

    @Test
    void shouldCreateCollectionWithTrimmedName() {
        when(repository.existsByNameIgnoreCase("Engineering")).thenReturn(false);
        when(repository.save(any(DocumentCollection.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DocumentCollection result =
                service.create("  Engineering  ", "Engineering documents");

        assertEquals("Engineering", result.getName());
        assertEquals("Engineering documents", result.getDescription());
        verify(repository).save(any(DocumentCollection.class));
    }

    @Test
    void shouldRejectDuplicateCollectionNameDuringCreation() {
        when(repository.existsByNameIgnoreCase("Engineering")).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> service.create("Engineering", "Duplicate"));

        verify(repository, never()).save(any(DocumentCollection.class));
    }

    @Test
    void shouldRejectInvalidCollectionNames() {
        assertThrows(IllegalArgumentException.class,
                () -> service.create(null, "Description"));
        assertThrows(IllegalArgumentException.class,
                () -> service.create("   ", "Description"));
        assertThrows(IllegalArgumentException.class,
                () -> service.create("A".repeat(121), "Description"));

        verify(repository, never()).save(any(DocumentCollection.class));
    }

    @Test
    void shouldUpdateCollection() {
        DocumentCollection existing =
                new DocumentCollection(1L, "Engineering", "Old description", null);

        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.existsByNameIgnoreCase("Research")).thenReturn(false);
        when(repository.save(any(DocumentCollection.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DocumentCollection result =
                service.update(1L, "Research", "Updated description");

        assertEquals("Research", result.getName());
        assertEquals("Updated description", result.getDescription());
        verify(repository).save(existing);
    }

    @Test
    void shouldRejectDuplicateNameDuringUpdate() {
        DocumentCollection existing =
                new DocumentCollection(1L, "Engineering", "Docs", null);

        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.existsByNameIgnoreCase("Finance")).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> service.update(1L, "Finance", "Updated"));

        verify(repository, never()).save(any(DocumentCollection.class));
    }

    @Test
    void shouldAllowUpdatingDescriptionWithoutChangingName() {
        DocumentCollection existing =
                new DocumentCollection(1L, "Engineering", "Old", null);

        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(any(DocumentCollection.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DocumentCollection result =
                service.update(1L, "engineering", "New description");

        assertEquals("Engineering", result.getName());
        assertEquals("New description", result.getDescription());
        verify(repository, never()).existsByNameIgnoreCase(anyString());
        verify(repository).save(existing);
    }

    @Test
    void shouldDeleteOnlyCollectionRegistryEntry() {
        DocumentCollection existing =
                new DocumentCollection(1L, "Engineering", "Docs", null);

        when(repository.findById(1L)).thenReturn(Optional.of(existing));

        assertDoesNotThrow(() -> service.delete(1L));

        verify(repository).delete(existing);
    }

    @Test
    void shouldNotDeleteWhenCollectionDoesNotExist() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.delete(999L));

        verify(repository, never()).delete(any(DocumentCollection.class));
    }
}