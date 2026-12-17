package com.duckstore.store.domain.packaging;

import com.duckstore.store.domain.order.ShippingMode;

import java.util.List;

/** Land: any package is filled with polystyrene balls (rule 6). */
public class LandProtection implements ProtectionStrategy {

    @Override
    public ShippingMode mode() {
        return ShippingMode.LAND;
    }

    @Override
    public List<Protection> protectionsFor(PackageType packageType) {
        return List.of(Protection.POLYSTYRENE_BALLS);
    }
}
