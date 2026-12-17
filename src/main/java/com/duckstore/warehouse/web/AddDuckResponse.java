package com.duckstore.warehouse.web;

/** {@code merged} is true when the stock was added to an existing duck instead of creating one. */
public record AddDuckResponse(DuckResponse duck, boolean merged) {
}
