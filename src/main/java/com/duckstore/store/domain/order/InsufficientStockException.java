package com.duckstore.store.domain.order;

/** Not enough active stock of the requested color and size to fill the order. */
public class InsufficientStockException extends RuntimeException {

    private final int requested;
    private final int available;

    public InsufficientStockException(int requested, int available) {
        super("Requested " + requested + " ducks but only " + available + " are in stock");
        this.requested = requested;
        this.available = available;
    }

    public int requested() {
        return requested;
    }

    public int available() {
        return available;
    }
}
