package com.duckstore.warehouse.persistence;

import com.duckstore.support.MySqlIntegrationTest;
import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;
import com.duckstore.warehouse.domain.Duck;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;

import java.math.BigDecimal;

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
    void storesEnumLabelsAsInTheBrief() {
        mapper.upsertAdd(add(Color.YELLOW, Size.XSMALL, "1.00", 1));
        String stored = jdbc.queryForObject("SELECT CONCAT(color, '/', size) FROM ducks", String.class);
        assertThat(stored).isEqualTo("Yellow/XSmall");
    }

    @Test
    void databaseRejectsNonPositivePrice() {
        // MySQL error 3819 (check constraint) is not mapped to DataIntegrityViolationException
        // by Spring's translator. API validation stops this earlier; the constraint is the backstop.
        assertThatThrownBy(() -> mapper.upsertAdd(add(Color.RED, Size.LARGE, "0.00", 1)))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("ck_ducks_price");
    }
}
