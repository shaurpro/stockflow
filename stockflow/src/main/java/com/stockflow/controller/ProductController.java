package com.stockflow.controller;

import com.stockflow.dto.CreateProductRequest;
import com.stockflow.dto.StockResponse;
import com.stockflow.model.Product;
import com.stockflow.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Controllers only translate between HTTP and the services. No business rules here. */
@RestController
@RequestMapping("/products")
public class ProductController {

    private final InventoryService inventory;

    public ProductController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Product create(@Valid @RequestBody CreateProductRequest request) {
        return inventory.createProduct(request.sku(), request.name());
    }

    @GetMapping("/{id}/stock")
    public StockResponse stock(@PathVariable("id") long id) {
        return StockResponse.of(id, inventory.getStock(id));
    }
}
