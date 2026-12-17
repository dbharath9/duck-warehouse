package com.duckstore.store.domain.packaging;

import com.duckstore.store.domain.order.ShippingMode;
import com.duckstore.warehouse.api.Size;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Decides the package (by size, rules 1–3) and its protection (by shipping mode, rules 4–7). */
public class PackagingPolicy {

    private static final Map<Size, PackageType> PACKAGE_BY_SIZE = new EnumMap<>(Map.of(
            Size.XLARGE, PackageType.WOOD,
            Size.LARGE, PackageType.WOOD,
            Size.MEDIUM, PackageType.CARDBOARD,
            Size.SMALL, PackageType.PLASTIC,
            Size.XSMALL, PackageType.PLASTIC));

    private final Map<ShippingMode, ProtectionStrategy> strategies;

    public PackagingPolicy(List<ProtectionStrategy> strategies) {
        this.strategies = strategies.stream()
                .collect(Collectors.toMap(ProtectionStrategy::mode, Function.identity(),
                        (a, b) -> { throw new IllegalArgumentException("Two strategies for " + a.mode()); },
                        () -> new EnumMap<>(ShippingMode.class)));
        if (this.strategies.size() != ShippingMode.values().length) {
            throw new IllegalArgumentException("Every shipping mode needs a protection strategy");
        }
    }

    public static PackagingPolicy standard() {
        return new PackagingPolicy(List.of(new AirProtection(), new LandProtection(), new SeaProtection()));
    }

    public Packaging packagingFor(Size size, ShippingMode mode) {
        PackageType type = PACKAGE_BY_SIZE.get(size);
        return new Packaging(type, strategies.get(mode).protectionsFor(type));
    }
}
