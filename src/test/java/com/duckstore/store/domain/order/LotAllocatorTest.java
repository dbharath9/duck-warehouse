package com.duckstore.store.domain.order;

import com.duckstore.warehouse.api.StockLot;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LotAllocatorTest {

    private final LotAllocator allocator = new LotAllocator();

    private static StockLot lot(String price, int quantity) {
        return new StockLot(new BigDecimal(price), quantity);
    }

    @Test
    void takesEverythingFromOneLotWhenItIsEnough() {
        assertThat(allocator.allocate(List.of(lot("10.00", 400)), 150))
                .containsExactly(new AllocatedLot(new BigDecimal("10.00"), 150));
    }

    @Test
    void fillsFromCheapestLotFirstAcrossPrices() {
        List<AllocatedLot> allocation = allocator.allocate(List.of(lot("12.50", 900), lot("10.00", 400)), 500);

        assertThat(allocation).containsExactly(
                new AllocatedLot(new BigDecimal("10.00"), 400),
                new AllocatedLot(new BigDecimal("12.50"), 100));
    }

    @Test
    void usesExactlyAllStock() {
        assertThat(allocator.allocate(List.of(lot("1.00", 2), lot("2.00", 3)), 5)).hasSize(2);
    }

    @Test
    void rejectsOrderLargerThanStock() {
        assertThatThrownBy(() -> allocator.allocate(List.of(lot("1.00", 2), lot("2.00", 3)), 6))
                .isInstanceOfSatisfying(InsufficientStockException.class, e -> {
                    assertThat(e.requested()).isEqualTo(6);
                    assertThat(e.available()).isEqualTo(5);
                });
    }

    @Test
    void rejectsOrderWhenThereIsNoStock() {
        assertThatThrownBy(() -> allocator.allocate(List.of(), 1))
                .isInstanceOfSatisfying(InsufficientStockException.class, e -> assertThat(e.available()).isZero());
    }
}
