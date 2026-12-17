package com.duckstore.store.domain.pricing;

import com.duckstore.store.domain.order.AllocatedLot;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Prices an order by running rules in a fixed order over a running total:
 * subtotal → volume discount → package → destination → shipping.
 * Each percentage applies to the running total at that point (see DECISIONS.md, D1).
 */
public class PricingPipeline {

    private final List<PricingRule> rules;

    public PricingPipeline(List<PricingRule> rules) {
        this.rules = List.copyOf(rules);
    }

    /** The rule order required by the exercise. To change pricing, change this list. */
    public static PricingPipeline standard() {
        return new PricingPipeline(List.of(
                new VolumeDiscountRule(),
                new PackageAdjustmentRule(),
                new CountryTaxRule(),
                new ShippingChargeRule(List.of(new LandShippingCharge(), new AirShippingCharge(),
                        new SeaShippingCharge()))));
    }

    public PriceBreakdown price(List<AllocatedLot> lots, PricingContext context) {
        BigDecimal subtotal = lots.stream().map(AllocatedLot::cost).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<BreakdownLine> lines = new ArrayList<>();
        lines.add(BreakdownLine.flat("SUBTOTAL", "Ducks: " + context.quantity() + " units", subtotal));

        BigDecimal running = Money.round(subtotal);
        for (PricingRule rule : rules) {
            for (BreakdownLine line : rule.apply(context, running)) {
                lines.add(line);
                running = running.add(line.amount());
            }
        }
        return new PriceBreakdown(lines, running);
    }
}
