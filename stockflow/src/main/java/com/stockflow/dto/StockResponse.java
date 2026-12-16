package com.stockflow.dto;

import com.stockflow.model.StockLevel;
import java.util.List;

/** Stock of one product: the total, and the split across warehouses. */
public record StockResponse(long productId, long totalAvailable, List<WarehouseStock> warehouses) {

    public record WarehouseStock(long warehouseId, int quantity) {
    }

    public static StockResponse of(long productId, List<StockLevel> levels) {
        long total = levels.stream().mapToLong(StockLevel::quantity).sum();
        List<WarehouseStock> split = levels.stream()
                .map(level -> new WarehouseStock(level.warehouseId(), level.quantity()))
                .toList();
        return new StockResponse(productId, total, split);
    }
}
