package com.stockflow.model;

import java.time.Instant;
import java.util.List;

/** An order together with the warehouse allocations that fulfil it. */
public record Order(long id, OrderStatus status, Instant createdAt, List<Allocation> allocations) {

    /** Records cannot be changed, so this returns a copy. */
    public Order withAllocations(List<Allocation> newAllocations) {
        return new Order(id, status, createdAt, newAllocations);
    }
}
