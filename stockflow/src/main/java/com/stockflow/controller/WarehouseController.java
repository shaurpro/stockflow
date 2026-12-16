package com.stockflow.controller;

import com.stockflow.dto.SetStockRequest;
import com.stockflow.dto.StockResponse;
import com.stockflow.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/warehouses")
public class WarehouseController {

    private final InventoryService inventory;

    public WarehouseController(InventoryService inventory) {
        this.inventory = inventory;
    }

    /** PUT, because it SETS the quantity: sending it twice gives the same result as once. */
    @PutMapping("/{id}/stock")
    public StockResponse setStock(@PathVariable("id") long id, @Valid @RequestBody SetStockRequest request) {
        return StockResponse.of(request.productId(),
                inventory.setStock(id, request.productId(), request.quantity()));
    }
}
