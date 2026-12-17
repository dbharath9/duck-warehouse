package com.duckstore.warehouse.application;

import com.duckstore.shared.error.NotFoundException;
import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;
import com.duckstore.warehouse.domain.Duck;
import com.duckstore.warehouse.domain.SortDirection;
import com.duckstore.warehouse.persistence.AddDuckCommand;
import com.duckstore.warehouse.persistence.DuckMapper;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Warehouse use cases. The merge rule and the "no duplicate active duck" invariant are
 * enforced by the database (see V1__create_ducks.sql); this class maps the outcomes.
 */
@Service
public class DuckService {

    private final DuckMapper mapper;

    public DuckService(DuckMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<Duck> list(SortDirection direction) {
        return mapper.findActive(direction);
    }

    @Transactional(readOnly = true)
    public Duck get(int id) {
        return mapper.findActiveById(id).orElseThrow(() -> notFound(id));
    }

    /** Adds stock: merges into the active duck with the same color, size and price, or creates one. */
    @Transactional
    public AddDuckResult add(Color color, Size size, BigDecimal price, int quantity) {
        AddDuckCommand cmd = new AddDuckCommand(color, size, price, quantity);
        int outcome = upsertWithDeadlockRetry(cmd);
        Duck duck = mapper.findActiveById(cmd.getId()).orElseThrow(() -> notFound(cmd.getId()));
        return new AddDuckResult(duck, outcome == DuckMapper.MERGED);
    }

    /** A deadlock victim's statement is rolled back by InnoDB, so one retry cannot double-count. */
    private int upsertWithDeadlockRetry(AddDuckCommand cmd) {
        try {
            return mapper.upsertAdd(cmd);
        } catch (PessimisticLockingFailureException deadlock) {
            return mapper.upsertAdd(cmd);
        }
    }

    private static NotFoundException notFound(int id) {
        return new NotFoundException("Duck " + id + " not found");
    }
}
