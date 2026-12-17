package com.duckstore.warehouse.application;

import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;
import com.duckstore.warehouse.api.StockLot;
import com.duckstore.warehouse.api.WarehouseQuery;
import com.duckstore.warehouse.persistence.DuckMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
class WarehouseQueryService implements WarehouseQuery {

    private final DuckMapper mapper;

    WarehouseQueryService(DuckMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockLot> findAvailableLots(Color color, Size size) {
        return mapper.findActiveLots(color, size);
    }
}
