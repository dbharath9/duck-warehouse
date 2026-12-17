package com.duckstore.warehouse.web;

import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record AddDuckRequest(
        @NotNull Color color,
        @NotNull Size size,
        @NotNull
        @DecimalMin(value = "0.00", inclusive = false, message = "must be greater than 0")
        @Digits(integer = 8, fraction = 2, message = "must have at most 8 digits and 2 decimals")
        BigDecimal price,
        @NotNull @Min(1) @Max(Limits.MAX_QUANTITY) Integer quantity) {
}
