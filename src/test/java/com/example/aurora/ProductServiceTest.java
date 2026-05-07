package com.example.aurora;

import com.example.aurora.model.Product;
import com.example.aurora.repository.ProductRepository;
import com.example.aurora.service.ProductService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    ProductRepository repository;

    @InjectMocks
    ProductService service;

    @Test
    void getAll_ReturnsProductList() {
        var product = new Product(1L, "Widget", "desc", BigDecimal.TEN, 5, Instant.now(), Instant.now());
        when(repository.findAll()).thenReturn(List.of(product));

        var result = service.getAll();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Widget");
        verify(repository).findAll();
    }

    @Test
    void getById_ReturnsProduct_WhenFound() {
        var product = new Product(1L, "Widget", "desc", BigDecimal.TEN, 5, Instant.now(), Instant.now());
        when(repository.findById(1L)).thenReturn(Optional.of(product));

        var result = service.getById(1L);

        assertThat(result.name()).isEqualTo("Widget");
        verify(repository).findById(1L);
    }

    @Test
    void getById_ThrowsException_WhenNotFound() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(999L))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("Product not found");
    }

    @Test
    void search_ReturnsFilteredProducts() {
        var product = new Product(1L, "Gadget Pro", "desc", BigDecimal.TEN, 5, Instant.now(), Instant.now());
        when(repository.findByNameContaining("gadget")).thenReturn(List.of(product));

        var result = service.search("gadget");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Gadget Pro");
        verify(repository).findByNameContaining("gadget");
    }

    @Test
    void create_SavesAndReturnsProduct() {
        var input = new Product("Widget", "desc", BigDecimal.TEN, 5);
        var saved = new Product(1L, "Widget", "desc", BigDecimal.TEN, 5, Instant.now(), Instant.now());
        when(repository.save(input)).thenReturn(saved);

        var result = service.create(input);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("Widget");
        verify(repository).save(input);
    }

    @Test
    void update_UpdatesAndReturnsProduct() {
        var input = new Product("New Name", "desc", BigDecimal.TEN, 5);
        var updated = new Product(1L, "New Name", "desc", BigDecimal.TEN, 5, Instant.now(), Instant.now());
        when(repository.update(1L, input)).thenReturn(Optional.of(updated));

        var result = service.update(1L, input);

        assertThat(result.name()).isEqualTo("New Name");
        verify(repository).update(1L, input);
    }

    @Test
    void update_ThrowsException_WhenNotFound() {
        var input = new Product("New Name", "desc", BigDecimal.TEN, 5);
        when(repository.update(999L, input)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(999L, input))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("Product not found");
    }

    @Test
    void delete_RemovesProduct() {
        when(repository.deleteById(1L)).thenReturn(true);

        service.delete(1L);

        verify(repository).deleteById(1L);
    }

    @Test
    void delete_ThrowsException_WhenNotFound() {
        when(repository.deleteById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(999L))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("Product not found");
    }
}
