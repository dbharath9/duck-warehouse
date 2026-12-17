package com.duckstore.store.web;

import com.duckstore.store.domain.order.ShippingMode;
import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record QuoteRequest(
        @NotNull Color color,
        @NotNull Size size,
        @NotNull @Min(1) @Max(1_000_000) Integer quantity,
        @NotBlank
        @Pattern(regexp = "[\\p{L} .'-]{2,60}", message = "must be a country name or code (letters only)")
        String country,
        @NotNull ShippingMode shippingMode) {
}
