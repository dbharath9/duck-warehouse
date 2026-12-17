package com.duckstore.store.domain.pricing;

import com.duckstore.store.domain.packaging.PackageType;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Rules 3–5: wood +5%, plastic +10%, cardboard −1% of the total cost. */
public class PackageAdjustmentRule implements PricingRule {

    private static final Map<PackageType, BigDecimal> RATES = new EnumMap<>(Map.of(
            PackageType.WOOD, new BigDecimal("0.05"),
            PackageType.PLASTIC, new BigDecimal("0.10"),
            PackageType.CARDBOARD, new BigDecimal("-0.01")));

    @Override
    public List<BreakdownLine> apply(PricingContext context, BigDecimal runningTotal) {
        PackageType type = context.packageType();
        BigDecimal rate = RATES.get(type);
        String description = (rate.signum() < 0 ? "Discount" : "Surcharge") + " for " + type.name().toLowerCase()
                + " package";
        return List.of(BreakdownLine.percentage("PACKAGE_" + type.name(), description, rate, runningTotal));
    }
}
