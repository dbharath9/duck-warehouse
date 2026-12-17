package com.duckstore.store.domain.order;

import java.math.BigDecimal;

/** Part of an order filled from one stock lot. */
public record AllocatedLot(BigDecimal unitPrice, int quantity) {

    public BigDecimal cost() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
