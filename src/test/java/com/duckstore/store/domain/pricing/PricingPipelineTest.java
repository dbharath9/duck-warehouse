package com.duckstore.store.domain.pricing;

import com.duckstore.store.domain.order.AllocatedLot;
import com.duckstore.store.domain.order.Destination;
import com.duckstore.store.domain.order.ShippingMode;
import com.duckstore.store.domain.packaging.PackageType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Pricing rules 1–12. Every expected total was computed by hand (see DECISIONS.md, D1):
 * percentages apply to the running total in rule order; shipping is added last.
 */
class PricingPipelineTest {

    private final PricingPipeline pipeline = PricingPipeline.standard();

    private static PriceBreakdown price(String unitPrice, int quantity, PackageType type, String country,
                                        ShippingMode mode) {
        List<AllocatedLot> lots = List.of(new AllocatedLot(new BigDecimal(unitPrice), quantity));
        return PricingPipeline.standard().price(lots,
                new PricingContext(quantity, type, Destination.of(country), mode));
    }

    @Test
    void workedExampleFromTheReadme() {
        // 150 Large ducks at 10.00 to the USA by air
        PriceBreakdown result = price("10.00", 150, PackageType.WOOD, "USA", ShippingMode.AIR);

        assertThat(result.lines()).extracting(BreakdownLine::code, BreakdownLine::amount).containsExactly(
                tuple("SUBTOTAL", new BigDecimal("1500.00")),
                tuple("VOLUME_DISCOUNT", new BigDecimal("-300.00")),
                tuple("PACKAGE_WOOD", new BigDecimal("60.00")),
                tuple("DESTINATION_US", new BigDecimal("226.80")),
                tuple("SHIPPING_AIR", new BigDecimal("4500.00")));
        assertThat(result.total()).isEqualByComparingTo("5986.80");
    }

    @ParameterizedTest(name = "{1} x {0} {2} to {3} by {4} = {5}")
    @CsvSource({
            // unit, qty, package, country, mode, expected total
            // 100 units: no volume discount. 1000 + 5% = 1050; +19% = 1249.50; land 1000 -> 2249.50
            "10.00, 100, WOOD,      India,   LAND, 2249.50",
            // 101 units: discount applies. 1010 -20% = 808; -1% = 799.92; +13% = 903.91 (903.9096); sea 400
            "10.00, 101, CARDBOARD, Bolivia, SEA,  1303.91",
            // plastic +10%, other country +15%: 50 x 3.20 = 160; +16 = 176; +26.40 = 202.40; air 1500
            "3.20,  50,  PLASTIC,   Germany, AIR,  1702.40",
            // 1000 units by air: no bulk reduction. 2000 -20% = 1600; +10% = 1760; +18% = 2076.80; air 30000
            "2.00,  1000, PLASTIC,  US,      AIR,  32076.80",
            // 1001 units by air: bulk reduction. 2002 -20% = 1601.60; +10% = 1761.76; +18% = 2078.88 (2078.8768);
            // air 30030 - 4504.50 = 25525.50 -> 27604.38
            "2.00,  1001, PLASTIC,  US,      AIR,  27604.38",
            // single cheap duck, cardboard, other: 0.99 -1% = 0.98 (0.9801); +15% = 0.15 (0.147); land 10
            "0.99,  1,   CARDBOARD, Japan,   LAND, 11.13",
    })
    void pricesToTheCent(String unitPrice, int quantity, PackageType type, String country, ShippingMode mode,
                         String expectedTotal) {
        assertThat(price(unitPrice, quantity, type, country, mode).total()).isEqualByComparingTo(expectedTotal);
    }

    @Test
    void airBulkReductionIsItsOwnLineOnTheAirChargeOnly() {
        PriceBreakdown result = price("2.00", 1001, PackageType.PLASTIC, "US", ShippingMode.AIR);

        BreakdownLine reduction = result.lines().getLast();
        assertThat(reduction.code()).isEqualTo("SHIPPING_AIR_BULK_REDUCTION");
        assertThat(reduction.base()).isEqualByComparingTo("30030.00");
        assertThat(reduction.amount()).isEqualByComparingTo("-4504.50");
    }

    @Test
    void seaChargeIsFlatRegardlessOfQuantity() {
        assertThat(price("1.00", 1, PackageType.PLASTIC, "US", ShippingMode.SEA).lines().getLast().amount())
                .isEqualByComparingTo("400.00");
        assertThat(price("1.00", 5000, PackageType.PLASTIC, "US", ShippingMode.SEA).lines().getLast().amount())
                .isEqualByComparingTo("400.00");
    }

    @Test
    void totalAlwaysEqualsSumOfLines() {
        for (ShippingMode mode : ShippingMode.values()) {
            for (PackageType type : PackageType.values()) {
                for (int quantity : new int[]{1, 99, 100, 101, 999, 1000, 1001, 4321}) {
                    PriceBreakdown result = price("7.33", quantity, type, "Bolivia", mode);
                    BigDecimal sum = result.lines().stream().map(BreakdownLine::amount)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    assertThat(result.total()).isEqualByComparingTo(sum);
                    assertThat(result.total().scale()).isEqualTo(2);
                }
            }
        }
    }

    @Test
    void subtotalSumsSeveralPriceLots() {
        List<AllocatedLot> lots = List.of(
                new AllocatedLot(new BigDecimal("10.00"), 400),
                new AllocatedLot(new BigDecimal("12.50"), 100));
        PriceBreakdown result = pipeline.price(lots,
                new PricingContext(500, PackageType.WOOD, Destination.of("US"), ShippingMode.SEA));

        // 4000 + 1250 = 5250; -20% = 4200; +5% = 4410; +18% = 5203.80; sea 400
        assertThat(result.lines().getFirst().amount()).isEqualByComparingTo("5250.00");
        assertThat(result.total()).isEqualByComparingTo("5603.80");
    }
}
