package com.duckstore.store.domain.pricing;

import java.math.BigDecimal;
import java.util.List;

/** Every line from subtotal to total. The total always equals the sum of the line amounts. */
public record PriceBreakdown(List<BreakdownLine> lines, BigDecimal total) {

    public PriceBreakdown {
        lines = List.copyOf(lines);
    }
}
