package com.stockflow.service;

import com.stockflow.exception.ConflictException;
import com.stockflow.exception.NotFoundException;
import com.stockflow.model.Product;
import com.stockflow.model.StockLevel;
import com.stockflow.repository.ProductRepository;
import com.stockflow.repository.StockRepository;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Products and their stock. */
@Service
public class InventoryService {

    private final ProductRepository products;
    private final StockRepository stock;

    public InventoryService(ProductRepository products, StockRepository stock) {
        this.products = products;
        this.stock = stock;
    }

    /**
     * Relies on the UNIQUE constraint rather than checking first. With
     * "check, then insert", two requests could both pass the check.
     */
    public Product createProduct(String sku, String name) {
        try {
            return products.insert(sku, name);
        } catch (DuplicateKeyException e) {
            throw new ConflictException("SKU " + sku + " already exists");
        }
    }

    @Transactional
    public List<StockLevel> setStock(long warehouseId, long productId, int quantity) {
        if (!stock.warehouseExists(warehouseId)) {
            throw new NotFoundException("Warehouse", warehouseId);
        }
        requireProduct(productId);
        try {
            stock.set(productId, warehouseId, quantity);
        } catch (DuplicateKeyException e) {
            // Two requests tried to create the same stock row at the same moment
            throw new ConflictException("Stock was just created by another request, please retry");
        }
        return stock.findByProduct(productId);
    }

    public List<StockLevel> getStock(long productId) {
        requireProduct(productId);
        return stock.findByProduct(productId);
    }

    private void requireProduct(long productId) {
        if (!products.exists(productId)) {
            throw new NotFoundException("Product", productId);
        }
    }
}
