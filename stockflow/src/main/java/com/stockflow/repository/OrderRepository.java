package com.stockflow.repository;

import com.stockflow.model.Allocation;
import com.stockflow.model.Order;
import com.stockflow.model.OrderStatus;
import java.sql.PreparedStatement;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class OrderRepository {

    private static final RowMapper<Allocation> ALLOCATION =
            (row, rowNumber) -> new Allocation(
                    row.getLong("product_id"), row.getLong("warehouse_id"), row.getInt("quantity"));

    private final JdbcTemplate jdbc;

    public OrderRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Throws DuplicateKeyException if an order with this key already exists. */
    public long insert(String idempotencyKey) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO orders (idempotency_key, status) VALUES (?, 'PLACED')", new String[] {"id"});
            statement.setString(1, idempotencyKey);
            return statement;
        }, keys);
        return Objects.requireNonNull(keys.getKey()).longValue();
    }

    public void insertAllocation(long orderId, Allocation allocation) {
        jdbc.update(
                "INSERT INTO allocations (order_id, product_id, warehouse_id, quantity) VALUES (?, ?, ?, ?)",
                orderId, allocation.productId(), allocation.warehouseId(), allocation.quantity());
    }

    /**
     * Runs the two queries one after the other, never one inside the other.
     *
     * <p>Outside a transaction, each query borrows its own connection. If the second
     * query ran inside the first one's row mapper, every request would hold one
     * connection while waiting for another. With enough requests at once the pool
     * runs dry and they all wait for each other.
     */
    public Optional<Order> findById(long orderId) {
        List<Order> found = jdbc.query(
                "SELECT id, status, created_at FROM orders WHERE id = ?",
                (row, rowNumber) -> new Order(
                        row.getLong("id"),
                        OrderStatus.valueOf(row.getString("status")),
                        row.getObject("created_at", OffsetDateTime.class).toInstant(),
                        List.of()),
                orderId);
        return found.stream().findFirst()
                .map(order -> order.withAllocations(findAllocations(orderId)));
    }

    public Optional<Long> findIdByKey(String idempotencyKey) {
        return jdbc.queryForList(
                "SELECT id FROM orders WHERE idempotency_key = ?", Long.class, idempotencyKey)
                .stream().findFirst();
    }

    /** Sorted by product then warehouse, the same order in which stock rows are locked. */
    public List<Allocation> findAllocations(long orderId) {
        return jdbc.query(
                "SELECT product_id, warehouse_id, quantity FROM allocations WHERE order_id = ? "
                        + "ORDER BY product_id, warehouse_id",
                ALLOCATION, orderId);
    }

    /**
     * Returns true only for the one caller that actually changed the status.
     * Two simultaneous cancels therefore cannot both give the stock back.
     */
    public boolean markCancelled(long orderId) {
        return jdbc.update(
                "UPDATE orders SET status = 'CANCELLED' WHERE id = ? AND status = 'PLACED'", orderId) == 1;
    }
}
