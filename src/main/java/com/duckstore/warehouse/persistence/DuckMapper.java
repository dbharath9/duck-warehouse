package com.duckstore.warehouse.persistence;

import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;
import com.duckstore.warehouse.api.StockLot;
import com.duckstore.warehouse.domain.Duck;
import com.duckstore.warehouse.domain.SortDirection;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** All SQL for the ducks table. Statements live in resources/mappers/DuckMapper.xml. */
@Mapper
public interface DuckMapper {

    /** Rows-affected value MySQL returns (with useAffectedRows=true) when a new duck was inserted. */
    int INSERTED = 1;
    /** Rows-affected value MySQL returns when the add was merged into an existing duck. */
    int MERGED = 2;

    /**
     * Atomic add-or-merge on (color, size, price) among active ducks.
     * Returns {@link #INSERTED} or {@link #MERGED}; sets {@code cmd.id} either way.
     */
    int upsertAdd(AddDuckCommand cmd);

    Optional<Duck> findActiveById(@Param("id") int id);

    /** Includes deleted rows; used to tell 404 from 409 after a 0-row update. */
    Optional<Duck> findById(@Param("id") int id);

    List<Duck> findActive(@Param("direction") SortDirection direction);

    /** Versioned edit. Returns 1 on success, 0 if the row is missing, deleted or the version is stale. */
    int updatePriceAndQuantity(@Param("id") int id,
                               @Param("price") BigDecimal price,
                               @Param("quantity") int quantity,
                               @Param("expectedVersion") int expectedVersion);

    /** Logical delete. Returns 1 if deleted now, 0 if already deleted or missing. */
    int softDelete(@Param("id") int id);

    /** Active lots with stock for one color + size, cheapest first. */
    List<StockLot> findActiveLots(@Param("color") Color color, @Param("size") Size size);
}
