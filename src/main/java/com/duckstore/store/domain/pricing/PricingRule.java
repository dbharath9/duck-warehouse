package com.duckstore.store.domain.pricing;

import java.math.BigDecimal;
import java.util.List;

/**
 * One step of the pricing pipeline (Chain of Responsibility). A rule sees the running total
 * after all earlier rules and returns the lines it adds; an empty list means it does not apply.
 */
public interface PricingRule {

    List<BreakdownLine> apply(PricingContext context, BigDecimal runningTotal);
}
