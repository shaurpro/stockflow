package com.stockflow;

import static org.assertj.core.api.Assertions.assertThat;

import com.stockflow.dto.OrderItemRequest;
import com.stockflow.exception.ConflictException;
import com.stockflow.exception.InsufficientStockException;
import com.stockflow.model.StockLevel;
import com.stockflow.service.InventoryService;
import com.stockflow.service.OrderService;
import com.stockflow.service.OrderService.PlaceResult;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Many threads against a real database: these tests prove the main claim of the project. */
@SpringBootTest
class OrderConcurrencyTest {

    private static final int THREADS = 50;

    @Autowired
    private OrderService orders;

    @Autowired
    private InventoryService inventory;

    @Test
    void fiftyBuyersForTenUnitsNeverOversell() throws Exception {
        long product = newProduct(6, 4);   // 10 units, split over two warehouses

        List<Boolean> outcomes = runTogether(i -> () -> {
            try {
                return orders.place(newKey(), List.of(new OrderItemRequest(product, 1))).created();
            } catch (InsufficientStockException e) {
                return false;
            }
        });

        assertThat(outcomes.stream().filter(sold -> sold).count()).isEqualTo(10);
        assertThat(available(product)).isZero();
    }

    @Test
    void ordersNamingProductsInOppositeOrderDoNotDeadlock() throws Exception {
        long first = newProduct(1000);
        long second = newProduct(1000);
        List<OrderItemRequest> forward =
                List.of(new OrderItemRequest(first, 1), new OrderItemRequest(second, 1));
        List<OrderItemRequest> backward =
                List.of(new OrderItemRequest(second, 1), new OrderItemRequest(first, 1));

        List<PlaceResult> results = runTogether(i -> () ->
                orders.place(newKey(), i % 2 == 0 ? forward : backward));

        assertThat(results).allMatch(PlaceResult::created);
        assertThat(available(first)).isEqualTo(1000 - THREADS);
        assertThat(available(second)).isEqualTo(1000 - THREADS);
    }

    @Test
    void sameKeySentFiftyTimesCreatesOneOrder() throws Exception {
        long product = newProduct(100);
        String key = newKey();

        List<PlaceResult> results = runTogether(i -> () ->
                orders.place(key, List.of(new OrderItemRequest(product, 3))));

        assertThat(results.stream().filter(PlaceResult::created).count()).isEqualTo(1);
        assertThat(results.stream().map(result -> result.order().id()).distinct().count()).isEqualTo(1);
        assertThat(available(product)).isEqualTo(97);
    }

    @Test
    void cancellingFiftyTimesReturnsTheStockOnce() throws Exception {
        long product = newProduct(10);
        long orderId = orders.place(newKey(), List.of(new OrderItemRequest(product, 4))).order().id();

        List<Boolean> outcomes = runTogether(i -> () -> {
            try {
                orders.cancel(orderId);
                return true;
            } catch (ConflictException e) {
                return false;
            }
        });

        assertThat(outcomes.stream().filter(cancelled -> cancelled).count()).isEqualTo(1);
        assertThat(available(product)).isEqualTo(10);
    }

    /** Starts all tasks at the same moment and collects their results. */
    private <T> List<T> runTogether(IntFunction<Callable<T>> taskForThread) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        try {
            CountDownLatch startGun = new CountDownLatch(1);
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                Callable<T> task = taskForThread.apply(i);
                futures.add(pool.submit(() -> {
                    startGun.await();
                    return task.call();
                }));
            }
            startGun.countDown();

            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));   // rethrows any unexpected failure
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    /** Creates a product with the given stock in warehouse 1, 2, ... */
    private long newProduct(int... quantities) {
        long product = inventory.createProduct("SKU-" + newKey().substring(0, 18), "Test product").id();
        for (int i = 0; i < quantities.length; i++) {
            inventory.setStock(i + 1, product, quantities[i]);
        }
        return product;
    }

    private long available(long product) {
        return inventory.getStock(product).stream().mapToLong(StockLevel::quantity).sum();
    }

    private static String newKey() {
        return UUID.randomUUID().toString();
    }
}
