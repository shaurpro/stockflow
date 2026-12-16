package com.stockflow.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Wrapper types (Long, Integer) are used instead of long and int so that a
 * missing field arrives as null and is rejected, rather than silently becoming 0.
 */
public record SetStockRequest(
        @NotNull Long productId,
        @NotNull @Min(0) @Max(1_000_000) Integer quantity) {
}
