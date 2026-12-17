package com.duckstore.warehouse.api;

import java.util.List;

/**
 * The warehouse module's only public entry point for other modules.
 * If the store module is ever split into its own service, this interface gets an HTTP adapter.
 */
public interface WarehouseQuery {

    /** Active ducks of this color and size that have stock, one lot per price, cheapest first. */
    List<StockLot> findAvailableLots(Color color, Size size);
}
