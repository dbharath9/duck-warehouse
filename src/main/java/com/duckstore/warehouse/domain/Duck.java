package com.duckstore.warehouse.domain;

import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A row of the ducks table. Timestamps are UTC (the JDBC connection uses serverTimezone=UTC). */
public record Duck(
        Integer id,
        Color color,
        Size size,
        BigDecimal price,
        int quantity,
        boolean deleted,
        int version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
