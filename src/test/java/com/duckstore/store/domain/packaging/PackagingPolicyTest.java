package com.duckstore.store.domain.packaging;

import com.duckstore.store.domain.order.ShippingMode;
import com.duckstore.warehouse.api.Size;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Every size × shipping mode combination against packaging rules 1–7. */
class PackagingPolicyTest {

    private final PackagingPolicy policy = PackagingPolicy.standard();

    @ParameterizedTest(name = "{0} by {1} -> {2} with {3}")
    @CsvSource({
            "XLARGE, AIR,  WOOD,      POLYSTYRENE_BALLS",
            "LARGE,  AIR,  WOOD,      POLYSTYRENE_BALLS",
            "MEDIUM, AIR,  CARDBOARD, POLYSTYRENE_BALLS",
            "SMALL,  AIR,  PLASTIC,   BUBBLE_WRAP_BAGS",
            "XSMALL, AIR,  PLASTIC,   BUBBLE_WRAP_BAGS",
            "XLARGE, LAND, WOOD,      POLYSTYRENE_BALLS",
            "LARGE,  LAND, WOOD,      POLYSTYRENE_BALLS",
            "MEDIUM, LAND, CARDBOARD, POLYSTYRENE_BALLS",
            "SMALL,  LAND, PLASTIC,   POLYSTYRENE_BALLS",
            "XSMALL, LAND, PLASTIC,   POLYSTYRENE_BALLS",
            "XLARGE, SEA,  WOOD,      MOISTURE_ABSORBING_BEADS BUBBLE_WRAP_BAGS",
            "LARGE,  SEA,  WOOD,      MOISTURE_ABSORBING_BEADS BUBBLE_WRAP_BAGS",
            "MEDIUM, SEA,  CARDBOARD, MOISTURE_ABSORBING_BEADS BUBBLE_WRAP_BAGS",
            "SMALL,  SEA,  PLASTIC,   MOISTURE_ABSORBING_BEADS BUBBLE_WRAP_BAGS",
            "XSMALL, SEA,  PLASTIC,   MOISTURE_ABSORBING_BEADS BUBBLE_WRAP_BAGS",
    })
    void choosesPackageAndProtection(Size size, ShippingMode mode, PackageType expectedType, String protections) {
        Packaging packaging = policy.packagingFor(size, mode);

        List<Protection> expected = Arrays.stream(protections.split(" ")).map(Protection::valueOf).toList();
        assertThat(packaging.packageType()).isEqualTo(expectedType);
        assertThat(packaging.protections()).containsExactlyElementsOf(expected);
    }
}
