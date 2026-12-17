package com.duckstore.warehouse.web;

import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;
import com.duckstore.warehouse.domain.Duck;

import java.math.BigDecimal;

public record DuckResponse(int id, Color color, Size size, BigDecimal price, int quantity, int version) {

    static DuckResponse from(Duck duck) {
        return new DuckResponse(duck.id(), duck.color(), duck.size(), duck.price(), duck.quantity(), duck.version());
    }
}
