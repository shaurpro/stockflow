package com.stockflow.service;

import com.stockflow.dto.OrderItemRequest;
import com.stockflow.exception.ConflictException;
import com.stockflow.exception.InvalidRequestException;
import com.stockflow.exception.NotFoundException;
import com.stockflow.model.Allocation;
import com.stockflow.model.Order;
import com.stockflow.repository.OrderRepository;
import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * Order use cases. Handles idempotency: sending the same request twice, for
 * example after a network timeout, must not create two orders.
 */
@Service
public class OrderService {

    private static final int MAX_KEY_LENGTH = 64;

    /** {@code created} is false when an existing order was returned for a repeated key. */
    public record PlaceResult(Order order, boolean created) {
    }

    private final OrderRepository orders;
    private final OrderTransactions transactions;

    public OrderService(OrderRepository orders, OrderTransactions transactions) {
        this.orders = orders;
        this.transactions = transactions;
    }

    public PlaceResult place(String idempotencyKey, List<OrderItemRequest> items) {
        if (idempotencyKey.isBlank() || idempotencyKey.length() > MAX_KEY_LENGTH) {
            throw new InvalidRequestException("Idempotency-Key must have 1 to " + MAX_KEY_LENGTH + " characters");
        }
        SortedMap<Long, Integer> quantities = new TreeMap<>();
        for (OrderItemRequest item : items) {
            quantities.merge(item.productId(), item.quantity(), Integer::sum);   // combine repeated products
        }

        // Common case of a retry: the order is already there
        Optional<Long> existing = orders.findIdByKey(idempotencyKey);
        if (existing.isPresent()) {
            return replay(existing.get(), quantities);
        }

        try {
            long orderId = transactions.place(idempotencyKey, quantities);
            return new PlaceResult(get(orderId), true);
        } catch (DuplicateKeyException e) {
            // Rare case: an identical request got in between the check and the insert.
            // The UNIQUE constraint stopped us, so return the order that won.
            long winnerId = orders.findIdByKey(idempotencyKey).orElseThrow(() -> e);
            return replay(winnerId, quantities);
        }
    }

    public Order get(long orderId) {
        return orders.findById(orderId).orElseThrow(() -> new NotFoundException("Order", orderId));
    }

    public Order cancel(long orderId) {
        transactions.cancel(orderId);
        return get(orderId);
    }

    /** Returns the earlier order, but refuses if the key was reused for a different one. */
    private PlaceResult replay(long orderId, SortedMap<Long, Integer> requested) {
        Order order = get(orderId);
        SortedMap<Long, Integer> original = new TreeMap<>();
        for (Allocation allocation : order.allocations()) {
            original.merge(allocation.productId(), allocation.quantity(), Integer::sum);
        }
        if (!original.equals(requested)) {
            throw new ConflictException("Idempotency-Key was already used for a different order");
        }
        return new PlaceResult(order, false);
    }
}
