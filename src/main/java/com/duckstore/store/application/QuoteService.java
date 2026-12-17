package com.duckstore.store.application;

import com.duckstore.shared.error.BusinessRuleException;
import com.duckstore.store.domain.order.AllocatedLot;
import com.duckstore.store.domain.order.InsufficientStockException;
import com.duckstore.store.domain.order.LotAllocator;
import com.duckstore.store.domain.order.Order;
import com.duckstore.store.domain.packaging.Packaging;
import com.duckstore.store.domain.packaging.PackagingPolicy;
import com.duckstore.store.domain.pricing.PriceBreakdown;
import com.duckstore.store.domain.pricing.PricingContext;
import com.duckstore.store.domain.pricing.PricingPipeline;
import com.duckstore.warehouse.api.WarehouseQuery;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Prices an order: stock lots from the warehouse → allocation → packaging → pricing. Read-only. */
@Service
public class QuoteService {

    private final WarehouseQuery warehouse;
    private final LotAllocator allocator;
    private final PackagingPolicy packagingPolicy;
    private final PricingPipeline pricing;

    public QuoteService(WarehouseQuery warehouse, LotAllocator allocator, PackagingPolicy packagingPolicy,
                        PricingPipeline pricing) {
        this.warehouse = warehouse;
        this.allocator = allocator;
        this.packagingPolicy = packagingPolicy;
        this.pricing = pricing;
    }

    public Quote quote(Order order) {
        List<AllocatedLot> lots = allocate(order);
        Packaging packaging = packagingPolicy.packagingFor(order.size(), order.shippingMode());
        PricingContext context = new PricingContext(order.quantity(), packaging.packageType(),
                order.destination(), order.shippingMode());
        PriceBreakdown price = pricing.price(lots, context);
        return new Quote(order, packaging, lots, price);
    }

    private List<AllocatedLot> allocate(Order order) {
        try {
            return allocator.allocate(warehouse.findAvailableLots(order.color(), order.size()), order.quantity());
        } catch (InsufficientStockException e) {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("color", order.color().label());
            details.put("size", order.size().label());
            details.put("requested", e.requested());
            details.put("available", e.available());
            throw new BusinessRuleException(e.getMessage(), details);
        }
    }
}
