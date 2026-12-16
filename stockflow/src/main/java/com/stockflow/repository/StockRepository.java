package com.stockflow.repository;

import com.stockflow.model.StockLevel;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class StockRepository {

    private static final RowMapper<StockLevel> STOCK_LEVEL =
            (row, rowNumber) -> new StockLevel(row.getLong("warehouse_id"), row.getInt("quantity"));

    private final JdbcTemplate jdbc;

    public StockRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<StockLevel> findByProduct(long productId) {
        return jdbc.query(
                "SELECT warehouse_id, quantity FROM stock WHERE product_id = ? ORDER BY warehouse_id",
                STOCK_LEVEL, productId);
    }

    /**
     * Reads the stock rows AND locks them until the current transaction ends.
     *
     * <p>FOR UPDATE is the heart of this project. A second order for the same
     * product waits on this line, then sees the quantity left by the first order.
     * Must be called inside a transaction, otherwise the lock is released at once.
     */
    public List<StockLevel> lockByProduct(long productId) {
        return jdbc.query(
                "SELECT warehouse_id, quantity FROM stock WHERE product_id = ? ORDER BY warehouse_id FOR UPDATE",
                STOCK_LEVEL, productId);
    }

    /** Adds to the available quantity. Pass a negative change to take units out. */
    public void adjust(long productId, long warehouseId, int change) {
        jdbc.update(
                "UPDATE stock SET quantity = quantity + ? WHERE product_id = ? AND warehouse_id = ?",
                change, productId, warehouseId);
    }

    /** Sets the available quantity, creating the row the first time. */
    public void set(long productId, long warehouseId, int quantity) {
        int updatedRows = jdbc.update(
                "UPDATE stock SET quantity = ? WHERE product_id = ? AND warehouse_id = ?",
                quantity, productId, warehouseId);
        if (updatedRows == 0) {
            jdbc.update(
                    "INSERT INTO stock (product_id, warehouse_id, quantity) VALUES (?, ?, ?)",
                    productId, warehouseId, quantity);
        }
    }

    public boolean warehouseExists(long warehouseId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM warehouses WHERE id = ?", Integer.class, warehouseId);
        return count != null && count > 0;
    }
}
