package com.duckstore.store.domain.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** USD amounts: always 2 decimals, rounded half-up. Never built from a double. */
public final class Money {

    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private Money() {
    }

    public static BigDecimal of(String amount) {
        return round(new BigDecimal(amount));
    }

    public static BigDecimal of(long amount) {
        return round(BigDecimal.valueOf(amount));
    }

    public static BigDecimal round(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    /** {@code rate} of {@code base}, rounded to the cent. A negative rate gives a discount. */
    public static BigDecimal percentOf(BigDecimal base, BigDecimal rate) {
        return round(base.multiply(rate));
    }
}
