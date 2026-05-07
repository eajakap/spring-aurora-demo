package com.example.aurora.repository;

import com.example.aurora.model.Product;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class ProductRepository {

    private final JdbcClient jdbcClient;

    public ProductRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<Product> findAll() {
        return jdbcClient.sql("SELECT * FROM products ORDER BY id")
                .query(ProductRepository::mapRow)
                .list();
    }

    public Optional<Product> findById(Long id) {
        return jdbcClient.sql("SELECT * FROM products WHERE id = :id")
                .param("id", id)
                .query(ProductRepository::mapRow)
                .optional();
    }

    public List<Product> findByNameContaining(String keyword) {
        return jdbcClient.sql("SELECT * FROM products WHERE name ILIKE :keyword ORDER BY id")
                .param("keyword", "%" + keyword + "%")
                .query(ProductRepository::mapRow)
                .list();
    }

    public Product save(Product product) {
        var keyHolder = new GeneratedKeyHolder();

        jdbcClient.sql("""
                INSERT INTO products (name, description, price, stock)
                VALUES (:name, :description, :price, :stock)
                """)
                .param("name", product.name())
                .param("description", product.description())
                .param("price", product.price())
                .param("stock", product.stock())
                .update(keyHolder, "id");

        Long id = keyHolder.getKeyAs(Long.class);
        return findById(id).orElseThrow();
    }

    public Optional<Product> update(Long id, Product product) {
        int updated = jdbcClient.sql("""
                UPDATE products
                SET name        = :name,
                    description = :description,
                    price       = :price,
                    stock       = :stock,
                    updated_at  = now()
                WHERE id = :id
                """)
                .param("id", id)
                .param("name", product.name())
                .param("description", product.description())
                .param("price", product.price())
                .param("stock", product.stock())
                .update();

        return updated > 0 ? findById(id) : Optional.empty();
    }

    public boolean deleteById(Long id) {
        int deleted = jdbcClient.sql("DELETE FROM products WHERE id = :id")
                .param("id", id)
                .update();
        return deleted > 0;
    }

    private static Product mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new Product(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getBigDecimal("price"),
                rs.getInt("stock"),
                rs.getTimestamp("created_at") != null
                        ? rs.getTimestamp("created_at").toInstant() : null,
                rs.getTimestamp("updated_at") != null
                        ? rs.getTimestamp("updated_at").toInstant() : null
        );
    }
}
