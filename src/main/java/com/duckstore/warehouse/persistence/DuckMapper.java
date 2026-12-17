package com.duckstore.warehouse.persistence;

import com.duckstore.warehouse.domain.Duck;
import com.duckstore.warehouse.domain.SortDirection;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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

    List<Duck> findActive(@Param("direction") SortDirection direction);
}
