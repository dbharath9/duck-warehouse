package com.duckstore.warehouse.application;

import com.duckstore.warehouse.domain.Duck;

/** The duck after an add, and whether the add was merged into an existing duck. */
public record AddDuckResult(Duck duck, boolean merged) {
}
