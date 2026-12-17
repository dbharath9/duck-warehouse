package com.duckstore.store.domain.order;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;

public enum ShippingMode {
    LAND("Land"), AIR("Air"), SEA("Sea");

    private final String label;

    ShippingMode(String label) {
        this.label = label;
    }

    @JsonValue
    public String label() {
        return label;
    }

    /** Accepts "Air", "AIR" or "air". */
    @JsonCreator
    public static ShippingMode fromLabel(String label) {
        return Arrays.stream(values())
                .filter(m -> m.label.equalsIgnoreCase(label))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unknown shipping mode '" + label + "'. Allowed: Land, Air, Sea"));
    }
}
