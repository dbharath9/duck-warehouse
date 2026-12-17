package com.duckstore.warehouse.api;

/** An enum whose database and JSON value is a human label such as "XLarge". */
public interface Labeled {
    String label();
}
