package com.stockflow.repository;

import com.stockflow.model.Product;
import java.sql.PreparedStatement;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/**
 * Repositories contain only SQL. The ? placeholders keep user input separate
 * from the query text, which prevents SQL injection.
 */
@Repository
public class ProductRepository {

    private final JdbcTemplate jdbc;

    public ProductRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Product insert(String sku, String name) {
        KeyHolder keys = new GeneratedKeyHolder();   // receives the id made by the database
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO products (sku, name) VALUES (?, ?)", new String[] {"id"});
            statement.setString(1, sku);
            statement.setString(2, name);
            return statement;
        }, keys);
        return new Product(Objects.requireNonNull(keys.getKey()).longValue(), sku, name);
    }

    public boolean exists(long productId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM products WHERE id = ?", Integer.class, productId);
        return count != null && count > 0;
    }
}
