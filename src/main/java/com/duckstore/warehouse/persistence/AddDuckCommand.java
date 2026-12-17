package com.duckstore.warehouse.persistence;

import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;

import java.math.BigDecimal;

/**
 * Parameter object for {@link DuckMapper#upsertAdd}. Mutable on purpose: MyBatis writes
 * the generated (or merged) row id back into {@code id}.
 */
public class AddDuckCommand {

    private Integer id;
    private final Color color;
    private final Size size;
    private final BigDecimal price;
    private final int quantity;

    public AddDuckCommand(Color color, Size size, BigDecimal price, int quantity) {
        this.color = color;
        this.size = size;
        this.price = price;
        this.quantity = quantity;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Color getColor() { return color; }
    public Size getSize() { return size; }
    public BigDecimal getPrice() { return price; }
    public int getQuantity() { return quantity; }
}
