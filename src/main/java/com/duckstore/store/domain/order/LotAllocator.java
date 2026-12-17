package com.duckstore.store.domain.order;

import com.duckstore.warehouse.api.StockLot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Fills an order from stock lots, cheapest first. One color and size can have several
 * prices in the warehouse; the order is priced from the lots it would actually use.
 */
public class LotAllocator {

    public List<AllocatedLot> allocate(List<StockLot> lots, int quantity) {
        List<StockLot> cheapestFirst = lots.stream()
                .filter(lot -> lot.quantity() > 0)
                .sorted(Comparator.comparing(StockLot::price))
                .toList();

        List<AllocatedLot> allocation = new ArrayList<>();
        int remaining = quantity;
        for (StockLot lot : cheapestFirst) {
            if (remaining == 0) {
                break;
            }
            int take = Math.min(remaining, lot.quantity());
            allocation.add(new AllocatedLot(lot.price(), take));
            remaining -= take;
        }
        if (remaining > 0) {
            int available = cheapestFirst.stream().mapToInt(StockLot::quantity).sum();
            throw new InsufficientStockException(quantity, available);
        }
        return List.copyOf(allocation);
    }
}
