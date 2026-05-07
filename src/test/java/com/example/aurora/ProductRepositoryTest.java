package com.example.aurora;

import com.example.aurora.model.Product;
import com.example.aurora.repository.ProductRepository;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Disabled
class ProductRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    ProductRepository repository;

    @Test
    void saveThenFindById() {
        Product saved = repository.save(
                new Product("Widget", "A fine widget", BigDecimal.valueOf(9.99), 100));

        assertThat(saved.id()).isNotNull();
        assertThat(saved.name()).isEqualTo("Widget");
        assertThat(saved.createdAt()).isNotNull();
    }

    @Test
    void findByNameContaining() {
        repository.save(new Product("Gadget Pro", "Pro gadget", BigDecimal.valueOf(49.99), 10));
        repository.save(new Product("Basic Gadget", "Basic gadget", BigDecimal.valueOf(19.99), 50));

        var results = repository.findByNameContaining("gadget");
        assertThat(results).hasSizeGreaterThanOrEqualTo(2);
    }

    @Test
    void updateProduct() {
        Product saved = repository.save(
                new Product("Old Name", "desc", BigDecimal.ONE, 1));

        Product updated = new Product("New Name", "desc", BigDecimal.TEN, 5);
        var result = repository.update(saved.id(), updated);

        assertThat(result).isPresent();
        assertThat(result.get().name()).isEqualTo("New Name");
        assertThat(result.get().price()).isEqualByComparingTo(BigDecimal.TEN);
    }

    @Test
    void deleteProduct() {
        Product saved = repository.save(
                new Product("To Delete", "desc", BigDecimal.ONE, 1));

        boolean deleted = repository.deleteById(saved.id());
        assertThat(deleted).isTrue();
        assertThat(repository.findById(saved.id())).isEmpty();
    }
}
