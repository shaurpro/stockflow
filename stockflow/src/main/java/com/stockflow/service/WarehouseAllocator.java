package com.stockflow.service;

import com.stockflow.exception.InsufficientStockException;
import com.stockflow.model.Allocation;
import com.stockflow.model.StockLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import org.springframework.stereotype.Component;

/**
 * Decides which warehouses supply one product, using as few warehouses as possible.
 *
 * <p>Greedy idea: always take from the warehouse with the most stock left.
 *
 * <p>Why it is optimal: the k largest warehouses together hold at least as much
 * as ANY other k warehouses. So if the k largest cannot cover the request, no
 * choice of k warehouses can.
 *
 * <p>Cost: O(n) to build the heap and O(log n) for each warehouse used, so
 * O(n + k log n) for n warehouses when k are used.
 *
 * <p>No database and no web code here, so it can be tested on its own.
 */
@Component
public class WarehouseAllocator {

    public List<Allocation> allocate(long productId, int requested, List<StockLevel> levels) {
        if (requested <= 0) {
            throw new IllegalArgumentException("requested must be positive");
        }

        // long, because adding many int quantities could overflow an int
        long available = levels.stream().mapToLong(StockLevel::quantity).sum();
        if (available < requested) {
            throw new InsufficientStockException(productId, requested, available);
        }

        // Largest quantity comes out first: see StockLevel.compareTo
        PriorityQueue<StockLevel> largestFirst = new PriorityQueue<>(levels);
        List<Allocation> result = new ArrayList<>();
        int remaining = requested;

        while (remaining > 0) {
            StockLevel warehouse = largestFirst.remove();
            int taken = Math.min(remaining, warehouse.quantity());
            result.add(new Allocation(productId, warehouse.warehouseId(), taken));
            remaining -= taken;
        }
        return result;
    }
}
