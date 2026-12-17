package com.duckstore.store.domain.pricing;

import com.duckstore.store.domain.order.ShippingMode;

import java.math.BigDecimal;
import java.util.List;

/** Rule 11: land shipment adds 10 USD per unit. */
public class LandShippingCharge implements ShippingCharge {

    private static final BigDecimal PER_UNIT = Money.of(10);

    @Override
    public ShippingMode mode() {
        return ShippingMode.LAND;
    }

    @Override
    public List<BreakdownLine> linesFor(int quantity) {
        return List.of(BreakdownLine.flat("SHIPPING_LAND", "Land shipment, 10 USD x " + quantity + " units",
                PER_UNIT.multiply(BigDecimal.valueOf(quantity))));
    }
}
