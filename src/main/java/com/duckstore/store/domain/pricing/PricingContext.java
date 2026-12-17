package com.duckstore.store.domain.pricing;

import com.duckstore.store.domain.order.Destination;
import com.duckstore.store.domain.order.ShippingMode;
import com.duckstore.store.domain.packaging.PackageType;

/** Everything about an order that pricing rules may look at. */
public record PricingContext(int quantity, PackageType packageType, Destination destination, ShippingMode shippingMode) {
}
