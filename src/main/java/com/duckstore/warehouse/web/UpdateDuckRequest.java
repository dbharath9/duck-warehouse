package com.duckstore.warehouse.web;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Only price and quantity can be edited. Color and size are not fields here, and unknown
 * fields are rejected, so sending them is a 400. {@code version} is the value the client read.
 */
public record UpdateDuckRequest(
        @DecimalMin(value = "0.00", inclusive = false, message = "must be greater than 0")
        @Digits(integer = 8, fraction = 2, message = "must have at most 8 digits and 2 decimals")
        BigDecimal price,
        @Min(0) @Max(Limits.MAX_QUANTITY) Integer quantity,
        @NotNull @Min(0) Integer version) {

    @AssertTrue(message = "price or quantity must be provided")
    public boolean isChangingSomething() {
        return price != null || quantity != null;
    }
}
