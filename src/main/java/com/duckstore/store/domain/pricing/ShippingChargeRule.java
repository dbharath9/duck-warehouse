package com.duckstore.store.domain.pricing;

import com.duckstore.store.domain.order.ShippingMode;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Adds shipping cost. Shipping is a flat charge added after the percentage rules, so it is not taxed. */
public class ShippingChargeRule implements PricingRule {

    private final Map<ShippingMode, ShippingCharge> charges;

    public ShippingChargeRule(List<ShippingCharge> charges) {
        this.charges = charges.stream().collect(Collectors.toMap(ShippingCharge::mode, Function.identity(),
                (a, b) -> { throw new IllegalArgumentException("Two charges for " + a.mode()); },
                () -> new EnumMap<>(ShippingMode.class)));
        if (this.charges.size() != ShippingMode.values().length) {
            throw new IllegalArgumentException("Every shipping mode needs a shipping charge");
        }
    }

    @Override
    public List<BreakdownLine> apply(PricingContext context, BigDecimal runningTotal) {
        return charges.get(context.shippingMode()).linesFor(context.quantity());
    }
}
