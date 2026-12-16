package com.stockflow.exception;

/**
 * Not enough units across all warehouses. Becomes HTTP 409.
 *
 * <p>It is a RuntimeException on purpose: Spring rolls a transaction back
 * automatically for unchecked exceptions, but not for checked ones.
 */
public class InsufficientStockException extends ConflictException {

    public InsufficientStockException(long productId, int requested, long available) {
        super("Product " + productId + ": requested " + requested + " but only " + available + " available");
    }
}
