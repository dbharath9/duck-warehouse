package com.duckstore.store.web;

import com.duckstore.store.application.Quote;
import com.duckstore.store.domain.order.ShippingMode;
import com.duckstore.store.domain.packaging.PackageType;
import com.duckstore.store.domain.packaging.Protection;
import com.duckstore.store.domain.pricing.BreakdownLine;
import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

public record QuoteResponse(
        Color color,
        Size size,
        int quantity,
        String destination,
        ShippingMode shippingMode,
        PackageType packageType,
        List<Protection> protection,
        String currency,
        List<LotLine> lots,
        List<Line> breakdown,
        BigDecimal total) {

    public record LotLine(BigDecimal unitPrice, int quantity, BigDecimal cost) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Line(String code, String description, BigDecimal rate, BigDecimal base, BigDecimal amount) {
        static Line from(BreakdownLine l) {
            return new Line(l.code(), l.description(), l.rate(), l.base(), l.amount());
        }
    }

    static QuoteResponse from(Quote quote) {
        var order = quote.order();
        return new QuoteResponse(
                order.color(), order.size(), order.quantity(), order.destination().code(), order.shippingMode(),
                quote.packaging().packageType(), quote.packaging().protections(), "USD",
                quote.lots().stream().map(l -> new LotLine(l.unitPrice(), l.quantity(), l.cost())).toList(),
                quote.price().lines().stream().map(Line::from).toList(),
                quote.price().total());
    }
}
