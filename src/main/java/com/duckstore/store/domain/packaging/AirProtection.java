package com.duckstore.store.domain.packaging;

import com.duckstore.store.domain.order.ShippingMode;

import java.util.List;

/** Air: wood or cardboard get polystyrene balls; plastic gets bubble-wrap bags (rules 4 and 5). */
public class AirProtection implements ProtectionStrategy {

    @Override
    public ShippingMode mode() {
        return ShippingMode.AIR;
    }

    @Override
    public List<Protection> protectionsFor(PackageType packageType) {
        return switch (packageType) {
            case WOOD, CARDBOARD -> List.of(Protection.POLYSTYRENE_BALLS);
            case PLASTIC -> List.of(Protection.BUBBLE_WRAP_BAGS);
        };
    }
}
