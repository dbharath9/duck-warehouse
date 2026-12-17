package com.duckstore.store.domain.pricing;

import com.duckstore.store.domain.order.Destination;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Rules 6–9: USA +18%, Bolivia +13%, India +19%, any other destination +15%. */
public class CountryTaxRule implements PricingRule {

    private static final Map<Destination, BigDecimal> RATES = Map.of(
            Destination.USA, new BigDecimal("0.18"),
            Destination.BOLIVIA, new BigDecimal("0.13"),
            Destination.INDIA, new BigDecimal("0.19"));
    private static final BigDecimal DEFAULT_RATE = new BigDecimal("0.15");

    @Override
    public List<BreakdownLine> apply(PricingContext context, BigDecimal runningTotal) {
        Destination destination = context.destination();
        BigDecimal rate = RATES.getOrDefault(destination, DEFAULT_RATE);
        return List.of(BreakdownLine.percentage("DESTINATION_" + destination.code().replace(' ', '_'),
                "Destination " + destination.code() + " surcharge", rate, runningTotal));
    }
}
