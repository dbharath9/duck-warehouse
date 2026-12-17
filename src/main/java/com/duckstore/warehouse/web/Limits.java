package com.duckstore.warehouse.web;

final class Limits {
    /** Upper bound per request; keeps stock well inside INT UNSIGNED and catches typos. */
    static final long MAX_QUANTITY = 1_000_000;

    private Limits() {
    }
}
