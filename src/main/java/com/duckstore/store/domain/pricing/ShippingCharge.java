package com.duckstore.store.domain.pricing;

import com.duckstore.store.domain.order.ShippingMode;

import java.util.List;

/** Strategy: the shipping cost lines for one shipping mode (rules 10–12). */
public interface ShippingCharge {

    ShippingMode mode();

    List<BreakdownLine> linesFor(int quantity);
}
