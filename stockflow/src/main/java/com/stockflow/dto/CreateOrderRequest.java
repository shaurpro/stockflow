package com.stockflow.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** {@code @Valid} tells the validator to also check each item inside the list. */
public record CreateOrderRequest(
        @NotEmpty @Size(max = 50) @Valid List<@NotNull OrderItemRequest> items) {
}
