package com.stockflow.dto;

import com.stockflow.model.Allocation;
import com.stockflow.model.Order;
import com.stockflow.model.OrderStatus;
import java.time.Instant;
import java.util.List;

/** What the client sees. Keeping it separate from the model lets either change on its own. */
public record OrderResponse(long id, OrderStatus status, Instant createdAt, List<Allocation> allocations) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(order.id(), order.status(), order.createdAt(), order.allocations());
    }
}
