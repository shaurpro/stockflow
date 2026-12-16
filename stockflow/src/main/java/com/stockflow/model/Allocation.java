package com.stockflow.model;

/** "Take this many units of this product from this warehouse." */
public record Allocation(long productId, long warehouseId, int quantity) {
}
