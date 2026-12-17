package com.duckstore.store.application;

import com.duckstore.store.domain.order.AllocatedLot;
import com.duckstore.store.domain.order.Order;
import com.duckstore.store.domain.packaging.Packaging;
import com.duckstore.store.domain.pricing.PriceBreakdown;

import java.util.List;

public record Quote(Order order, Packaging packaging, List<AllocatedLot> lots, PriceBreakdown price) {
}
