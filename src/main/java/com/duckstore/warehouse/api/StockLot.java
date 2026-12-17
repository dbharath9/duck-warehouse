package com.duckstore.warehouse.api;

import java.math.BigDecimal;

/** Units in stock of one color + size at one unit price. */
public record StockLot(BigDecimal price, int quantity) {
}
