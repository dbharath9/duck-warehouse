package com.duckstore.store.domain.order;

import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;

/** An order to be priced. It carries no price: prices come from warehouse stock. */
public record Order(Color color, Size size, int quantity, Destination destination, ShippingMode shippingMode) {

    public Order {
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity must be at least 1");
        }
    }
}
