package com.duckstore.store.domain.packaging;

import com.duckstore.store.domain.order.ShippingMode;

import java.util.List;

/** Strategy: how a package is filled for one shipping mode. */
public interface ProtectionStrategy {

    ShippingMode mode();

    List<Protection> protectionsFor(PackageType packageType);
}
