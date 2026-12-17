package com.duckstore.store.domain.pricing;

import java.math.BigDecimal;

/**
 * One itemised step of a price. {@code rate} and {@code base} are set for percentage steps
 * (e.g. rate -0.20 of base 1500.00 gives amount -300.00) and null for flat charges.
 */
public record BreakdownLine(String code, String description, BigDecimal rate, BigDecimal base, BigDecimal amount) {

    public static BreakdownLine flat(String code, String description, BigDecimal amount) {
        return new BreakdownLine(code, description, null, null, Money.round(amount));
    }

    public static BreakdownLine percentage(String code, String description, BigDecimal rate, BigDecimal base) {
        return new BreakdownLine(code, description, rate, base, Money.percentOf(base, rate));
    }
}
