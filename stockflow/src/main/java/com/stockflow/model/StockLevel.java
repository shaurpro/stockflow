package com.stockflow.model;

/**
 * Units of one product available in one warehouse.
 *
 * <p>The natural order puts the LARGEST quantity first, so a PriorityQueue of
 * StockLevels behaves as a max-heap. Ties go to the lower warehouse id, which
 * keeps results predictable.
 */
public record StockLevel(long warehouseId, int quantity) implements Comparable<StockLevel> {

    @Override
    public int compareTo(StockLevel other) {
        int largestFirst = Integer.compare(other.quantity, this.quantity);
        return largestFirst != 0 ? largestFirst : Long.compare(this.warehouseId, other.warehouseId);
    }
}
