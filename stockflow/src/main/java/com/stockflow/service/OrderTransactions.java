package com.stockflow.service;

import com.stockflow.exception.ConflictException;
import com.stockflow.exception.NotFoundException;
import com.stockflow.model.Allocation;
import com.stockflow.model.StockLevel;
import com.stockflow.repository.OrderRepository;
import com.stockflow.repository.ProductRepository;
import com.stockflow.repository.StockRepository;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The two all-or-nothing database operations on orders.
 *
 * <p>Why a separate class from OrderService? {@code @Transactional} works through
 * a proxy that Spring wraps around the object. A method calling another method of
 * its OWN class skips that proxy, and no transaction would start.
 */
@Component
public class OrderTransactions {

    private final ProductRepository products;
    private final StockRepository stock;
    private final OrderRepository orders;
    private final WarehouseAllocator allocator;

    public OrderTransactions(ProductRepository products, StockRepository stock,
                             OrderRepository orders, WarehouseAllocator allocator) {
        this.products = products;
        this.stock = stock;
        this.orders = orders;
        this.allocator = allocator;
    }

    /**
     * Places an order for several products, or changes nothing at all.
     *
     * <p>A SortedMap is required, not just a Map: products are locked in
     * increasing id order. If order A locked product 1 then 2 while order B locked
     * 2 then 1, each could wait for the other forever (a deadlock). With one fixed
     * order, that circle cannot form.
     *
     * @param quantities product id to number of units
     */
    @Transactional
    public long place(String idempotencyKey, SortedMap<Long, Integer> quantities) {
        long orderId = orders.insert(idempotencyKey);

        for (Map.Entry<Long, Integer> item : quantities.entrySet()) {
            long productId = item.getKey();
            if (!products.exists(productId)) {
                throw new NotFoundException("Product", productId);
            }

            List<StockLevel> levels = stock.lockByProduct(productId);   // 1. lock and read
            List<Allocation> chosen =
                    allocator.allocate(productId, item.getValue(), levels); // 2. decide
            for (Allocation allocation : chosen) {                      // 3. write
                stock.adjust(productId, allocation.warehouseId(), -allocation.quantity());
                orders.insertAllocation(orderId, allocation);
            }
        }
        return orderId;
        // Commit happens here and releases every lock. Any exception above undoes
        // everything, including the order row, so the same key can be used again.
    }

    /** Cancels the order and returns its units to the warehouses they came from. */
    @Transactional
    public void cancel(long orderId) {
        if (!orders.markCancelled(orderId)) {
            if (orders.findById(orderId).isEmpty()) {
                throw new NotFoundException("Order", orderId);
            }
            throw new ConflictException("Order " + orderId + " is already cancelled");
        }
        for (Allocation allocation : orders.findAllocations(orderId)) {
            stock.adjust(allocation.productId(), allocation.warehouseId(), allocation.quantity());
        }
    }
}
