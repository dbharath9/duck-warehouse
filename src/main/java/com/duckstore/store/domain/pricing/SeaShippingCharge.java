package com.duckstore.store.domain.pricing;

import com.duckstore.store.domain.order.ShippingMode;

import java.util.List;

/** Rule 10: sea shipment adds a flat 400 USD. */
public class SeaShippingCharge implements ShippingCharge {

    @Override
    public ShippingMode mode() {
        return ShippingMode.SEA;
    }

    @Override
    public List<BreakdownLine> linesFor(int quantity) {
        return List.of(BreakdownLine.flat("SHIPPING_SEA", "Sea shipment, flat fee", Money.of(400)));
    }
}
