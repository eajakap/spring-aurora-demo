package com.example.aurora.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;

public record Product(
        Long id,
        @NotBlank String name,
        String description,
        @Positive BigDecimal price,
        int stock,
        Instant createdAt,
        Instant updatedAt
) {
    // Constructor for create requests (no id, no timestamps — DB sets them)
    public Product(String name, String description, BigDecimal price, int stock) {
        this(null, name, description, price, stock, null, null);
    }
}
