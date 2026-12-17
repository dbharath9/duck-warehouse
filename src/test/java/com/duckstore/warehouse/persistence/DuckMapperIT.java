package com.duckstore.warehouse.persistence;

import com.duckstore.support.MySqlIntegrationTest;
import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;
import com.duckstore.warehouse.api.StockLot;
import com.duckstore.warehouse.domain.Duck;
import com.duckstore.warehouse.domain.SortDirection;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Every DuckMapper statement against a real MySQL 8. */
class DuckMapperIT extends MySqlIntegrationTest {

    @Autowired DuckMapper mapper;

    private static AddDuckCommand add(Color color, Size size, String price, int quantity) {
        return new AddDuckCommand(color, size, new BigDecimal(price), quantity);
    }

    @Test
    void addsNewDuckThenMergesSameColorSizeAndPrice() {
        AddDuckCommand first = add(Color.RED, Size.XLARGE, "200.00", 10);
        assertThat(mapper.upsertAdd(first)).isEqualTo(DuckMapper.INSERTED);

        AddDuckCommand second = add(Color.RED, Size.XLARGE, "200.0", 5);   // same price, other scale
        assertThat(mapper.upsertAdd(second)).isEqualTo(DuckMapper.MERGED);
        assertThat(second.getId()).isEqualTo(first.getId());

        Duck duck = mapper.findActiveById(first.getId()).orElseThrow();
        assertThat(duck.quantity()).isEqualTo(15);
        assertThat(duck.version()).isEqualTo(1);
        assertThat(duck.color()).isEqualTo(Color.RED);
        assertThat(duck.size()).isEqualTo(Size.XLARGE);
        assertThat(duck.price()).isEqualByComparingTo("200.00");
    }

    @Test
    void differentPriceCreatesSeparateDuck() {
        mapper.upsertAdd(add(Color.RED, Size.LARGE, "10.00", 1));
        assertThat(mapper.upsertAdd(add(Color.RED, Size.LARGE, "12.50", 1))).isEqualTo(DuckMapper.INSERTED);
        assertThat(mapper.findActive(SortDirection.ASC)).hasSize(2);
    }

    @Test
    void storesEnumLabelsAsInTheBrief() {
        mapper.upsertAdd(add(Color.YELLOW, Size.XSMALL, "1.00", 1));
        String stored = jdbc.queryForObject("SELECT CONCAT(color, '/', size) FROM ducks", String.class);
        assertThat(stored).isEqualTo("Yellow/XSmall");
    }

    @Test
    void listsActiveDucksSortedByQuantityBothWays() {
        mapper.upsertAdd(add(Color.RED, Size.LARGE, "1.00", 30));
        mapper.upsertAdd(add(Color.GREEN, Size.LARGE, "1.00", 10));
        AddDuckCommand gone = add(Color.BLACK, Size.LARGE, "1.00", 20);
        mapper.upsertAdd(gone);
        mapper.softDelete(gone.getId());

        assertThat(mapper.findActive(SortDirection.ASC)).extracting(Duck::quantity).containsExactly(10, 30);
        assertThat(mapper.findActive(SortDirection.DESC)).extracting(Duck::quantity).containsExactly(30, 10);
    }

    @Test
    void editSucceedsWithCurrentVersionAndFailsWhenStale() {
        AddDuckCommand cmd = add(Color.GREEN, Size.MEDIUM, "8.75", 100);
        mapper.upsertAdd(cmd);

        assertThat(mapper.updatePriceAndQuantity(cmd.getId(), new BigDecimal("9.00"), 80, 0)).isEqualTo(1);
        assertThat(mapper.updatePriceAndQuantity(cmd.getId(), new BigDecimal("9.50"), 70, 0)).isZero();

        Duck duck = mapper.findById(cmd.getId()).orElseThrow();
        assertThat(duck.price()).isEqualByComparingTo("9.00");
        assertThat(duck.quantity()).isEqualTo(80);
        assertThat(duck.version()).isEqualTo(1);
    }

    @Test
    void editIntoAnotherActiveDucksPriceViolatesTheUniqueKey() {
        mapper.upsertAdd(add(Color.RED, Size.SMALL, "5.00", 1));
        AddDuckCommand other = add(Color.RED, Size.SMALL, "6.00", 1);
        mapper.upsertAdd(other);

        assertThatThrownBy(() -> mapper.updatePriceAndQuantity(other.getId(), new BigDecimal("5.00"), 1, 0))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void softDeleteHidesDuckKeepsRowAndAllowsReAdd() {
        AddDuckCommand cmd = add(Color.BLACK, Size.SMALL, "3.00", 4);
        mapper.upsertAdd(cmd);

        assertThat(mapper.softDelete(cmd.getId())).isEqualTo(1);
        assertThat(mapper.softDelete(cmd.getId())).isZero();                 // already deleted
        assertThat(mapper.findActiveById(cmd.getId())).isEmpty();
        assertThat(mapper.findById(cmd.getId())).get().extracting(Duck::deleted).isEqualTo(true);
        assertThat(mapper.updatePriceAndQuantity(cmd.getId(), new BigDecimal("3.00"), 1, 1)).isZero();

        AddDuckCommand again = add(Color.BLACK, Size.SMALL, "3.00", 2);
        assertThat(mapper.upsertAdd(again)).isEqualTo(DuckMapper.INSERTED);
        assertThat(again.getId()).isNotEqualTo(cmd.getId());
    }

    @Test
    void lotsAreActiveInStockAndCheapestFirst() {
        mapper.upsertAdd(add(Color.RED, Size.LARGE, "12.50", 900));
        mapper.upsertAdd(add(Color.RED, Size.LARGE, "10.00", 400));
        AddDuckCommand empty = add(Color.RED, Size.LARGE, "9.00", 1);
        mapper.upsertAdd(empty);
        mapper.updatePriceAndQuantity(empty.getId(), new BigDecimal("9.00"), 0, 0);
        AddDuckCommand deleted = add(Color.RED, Size.LARGE, "8.00", 50);
        mapper.upsertAdd(deleted);
        mapper.softDelete(deleted.getId());
        mapper.upsertAdd(add(Color.RED, Size.MEDIUM, "1.00", 50));            // other size

        assertThat(mapper.findActiveLots(Color.RED, Size.LARGE)).containsExactly(
                new StockLot(new BigDecimal("10.00"), 400),
                new StockLot(new BigDecimal("12.50"), 900));
    }

    @Test
    void databaseRejectsNonPositivePrice() {
        // MySQL error 3819 (check constraint) is not mapped to DataIntegrityViolationException
        // by Spring's translator. API validation stops this earlier; the constraint is the backstop.
        assertThatThrownBy(() -> mapper.upsertAdd(add(Color.RED, Size.LARGE, "0.00", 1)))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("ck_ducks_price");
    }

    @Test
    void concurrentAddsOfSameDuckMergeIntoOneRow() throws Exception {
        int threads = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return mapper.upsertAdd(add(Color.YELLOW, Size.MEDIUM, "4.20", 3));
            }));
        }
        start.countDown();
        int inserted = 0;
        for (Future<Integer> result : results) {
            if (result.get() == DuckMapper.INSERTED) {
                inserted++;
            }
        }
        pool.shutdown();

        List<Duck> ducks = mapper.findActive(SortDirection.ASC);
        assertThat(ducks).hasSize(1);
        assertThat(ducks.getFirst().quantity()).isEqualTo(threads * 3);
        assertThat(inserted).isEqualTo(1);
    }
}
