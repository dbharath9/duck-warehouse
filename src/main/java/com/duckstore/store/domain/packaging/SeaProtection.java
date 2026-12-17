package com.duckstore.store.domain.packaging;

import com.duckstore.store.domain.order.ShippingMode;

import java.util.List;

/** Sea: any package gets moisture-absorbing beads and bubble-wrap bags (rule 7). */
public class SeaProtection implements ProtectionStrategy {

    @Override
    public ShippingMode mode() {
        return ShippingMode.SEA;
    }

    @Override
    public List<Protection> protectionsFor(PackageType packageType) {
        return List.of(Protection.MOISTURE_ABSORBING_BEADS, Protection.BUBBLE_WRAP_BAGS);
    }
}
