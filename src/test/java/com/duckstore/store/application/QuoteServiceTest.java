package com.duckstore.store.application;

import com.duckstore.shared.error.BusinessRuleException;
import com.duckstore.store.domain.order.Destination;
import com.duckstore.store.domain.order.LotAllocator;
import com.duckstore.store.domain.order.Order;
import com.duckstore.store.domain.order.ShippingMode;
import com.duckstore.store.domain.packaging.PackageType;
import com.duckstore.store.domain.packaging.PackagingPolicy;
import com.duckstore.store.domain.packaging.Protection;
import com.duckstore.store.domain.pricing.PricingPipeline;
import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;
import com.duckstore.warehouse.api.StockLot;
import com.duckstore.warehouse.api.WarehouseQuery;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuoteServiceTest {

    /** A fake warehouse: Red/Large at two prices, nothing else. */
    private final WarehouseQuery warehouse = (color, size) ->
            color == Color.RED && size == Size.LARGE
                    ? List.of(new StockLot(new BigDecimal("10.00"), 400), new StockLot(new BigDecimal("12.50"), 900))
                    : List.of();

    private final QuoteService service = new QuoteService(warehouse, new LotAllocator(),
            PackagingPolicy.standard(), PricingPipeline.standard());

    @Test
    void quotesUsingWarehousePricesPackagingAndPricing() {
        Quote quote = service.quote(new Order(Color.RED, Size.LARGE, 150, Destination.of("USA"), ShippingMode.AIR));

        assertThat(quote.packaging().packageType()).isEqualTo(PackageType.WOOD);
        assertThat(quote.packaging().protections()).containsExactly(Protection.POLYSTYRENE_BALLS);
        assertThat(quote.lots()).hasSize(1);
        assertThat(quote.price().total()).isEqualByComparingTo("5986.80");
    }

    @Test
    void spillsIntoTheNextPriceWhenCheapestLotRunsOut() {
        Quote quote = service.quote(new Order(Color.RED, Size.LARGE, 500, Destination.of("US"), ShippingMode.SEA));

        assertThat(quote.lots()).extracting(l -> l.unitPrice().toPlainString(), l -> l.quantity())
                .containsExactly(org.assertj.core.groups.Tuple.tuple("10.00", 400),
                        org.assertj.core.groups.Tuple.tuple("12.50", 100));
        assertThat(quote.price().total()).isEqualByComparingTo("5603.80");
    }

    @Test
    void reportsShortStockAsBusinessRuleViolation() {
        assertThatThrownBy(() -> service.quote(
                new Order(Color.RED, Size.LARGE, 1301, Destination.of("US"), ShippingMode.SEA)))
                .isInstanceOfSatisfying(BusinessRuleException.class, e -> {
                    assertThat(e.details()).containsEntry("requested", 1301).containsEntry("available", 1300);
                });
    }

    @Test
    void reportsUnknownDuckAsNoStock() {
        assertThatThrownBy(() -> service.quote(
                new Order(Color.BLACK, Size.SMALL, 1, Destination.of("US"), ShippingMode.SEA)))
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> assertThat(e.details()).containsEntry("available", 0));
    }
}
