package com.duckstore.store.domain.pricing;

import java.math.BigDecimal;
import java.util.List;

/** Rule 2: an order of more than 100 units gets 20% off the total cost. */
public class VolumeDiscountRule implements PricingRule {

    static final int THRESHOLD = 100;
    static final BigDecimal RATE = new BigDecimal("-0.20");

    @Override
    public List<BreakdownLine> apply(PricingContext context, BigDecimal runningTotal) {
        if (context.quantity() <= THRESHOLD) {
            return List.of();
        }
        return List.of(BreakdownLine.percentage("VOLUME_DISCOUNT",
                "More than " + THRESHOLD + " units: 20% discount", RATE, runningTotal));
    }
}
