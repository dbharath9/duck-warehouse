package com.duckstore.store.domain.pricing;

import com.duckstore.store.domain.order.ShippingMode;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Rule 12: air shipment adds 30 USD per unit; above 1000 units that charge is reduced by 15%. */
public class AirShippingCharge implements ShippingCharge {

    private static final BigDecimal PER_UNIT = Money.of(30);
    static final int BULK_THRESHOLD = 1000;
    private static final BigDecimal BULK_REDUCTION = new BigDecimal("-0.15");

    @Override
    public ShippingMode mode() {
        return ShippingMode.AIR;
    }

    @Override
    public List<BreakdownLine> linesFor(int quantity) {
        BigDecimal charge = PER_UNIT.multiply(BigDecimal.valueOf(quantity));
        List<BreakdownLine> lines = new ArrayList<>();
        lines.add(BreakdownLine.flat("SHIPPING_AIR", "Air shipment, 30 USD x " + quantity + " units", charge));
        if (quantity > BULK_THRESHOLD) {
            lines.add(BreakdownLine.percentage("SHIPPING_AIR_BULK_REDUCTION",
                    "More than " + BULK_THRESHOLD + " units: air charge reduced by 15%",
                    BULK_REDUCTION, Money.round(charge)));
        }
        return List.copyOf(lines);
    }
}
