package com.stockflow.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stockflow.exception.InsufficientStockException;
import com.stockflow.model.Allocation;
import com.stockflow.model.StockLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Plain unit tests: no Spring, no database, so they run in milliseconds. */
class WarehouseAllocatorTest {

    private final WarehouseAllocator allocator = new WarehouseAllocator();

    @Test
    void usesOneWarehouseWhenTheLargestCanCoverTheOrder() {
        List<Allocation> result = allocator.allocate(7, 8,
                List.of(new StockLevel(1, 5), new StockLevel(2, 10), new StockLevel(3, 4)));

        assertThat(result).containsExactly(new Allocation(7, 2, 8));
    }

    @Test
    void splitsAcrossTheLargestWarehousesWhenNeeded() {
        List<Allocation> result = allocator.allocate(7, 13,
                List.of(new StockLevel(1, 5), new StockLevel(2, 10), new StockLevel(3, 4)));

        assertThat(result).containsExactly(new Allocation(7, 2, 10), new Allocation(7, 1, 3));
    }

    @Test
    void breaksTiesByLowerWarehouseId() {
        List<Allocation> result = allocator.allocate(7, 5,
                List.of(new StockLevel(3, 5), new StockLevel(1, 5)));

        assertThat(result).containsExactly(new Allocation(7, 1, 5));
    }

    @Test
    void canUseEveryLastUnit() {
        List<Allocation> result = allocator.allocate(7, 9,
                List.of(new StockLevel(1, 5), new StockLevel(2, 0), new StockLevel(3, 4)));

        assertThat(result).containsExactly(new Allocation(7, 1, 5), new Allocation(7, 3, 4));
    }

    @Test
    void refusesWhenThereIsNotEnoughStock() {
        assertThatThrownBy(() -> allocator.allocate(7, 10, List.of(new StockLevel(1, 9))))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("only 9 available");
        assertThatThrownBy(() -> allocator.allocate(7, 1, List.of()))
                .isInstanceOf(InsufficientStockException.class);
    }

    /** Compares greedy with trying every possible set of warehouses, on 2000 random cases. */
    @Test
    void neverUsesMoreWarehousesThanBruteForce() {
        Random random = new Random(42);   // fixed seed, so a failure can be reproduced
        for (int round = 0; round < 2000; round++) {
            List<StockLevel> levels = new ArrayList<>();
            int total = 0;
            int warehouses = 1 + random.nextInt(8);
            for (int id = 1; id <= warehouses; id++) {
                int quantity = 1 + random.nextInt(20);
                levels.add(new StockLevel(id, quantity));
                total += quantity;
            }
            int requested = 1 + random.nextInt(total);

            List<Allocation> result = allocator.allocate(7, requested, levels);

            assertThat(result).hasSize(fewestWarehouses(levels, requested));
            assertThat(result.stream().mapToInt(Allocation::quantity).sum()).isEqualTo(requested);
        }
    }

    /** Each bit of "set" says whether one warehouse is included. */
    private int fewestWarehouses(List<StockLevel> levels, int requested) {
        int fewest = Integer.MAX_VALUE;
        for (int set = 1; set < (1 << levels.size()); set++) {
            int units = 0;
            for (int i = 0; i < levels.size(); i++) {
                if ((set & (1 << i)) != 0) {
                    units += levels.get(i).quantity();
                }
            }
            if (units >= requested) {
                fewest = Math.min(fewest, Integer.bitCount(set));
            }
        }
        return fewest;
    }
}
