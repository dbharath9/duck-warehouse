package com.duckstore.store.domain.order;

import java.util.Locale;
import java.util.Map;

/**
 * A destination country, normalised so that "USA", "us" and "United States" are the same.
 * Countries the pricing rules name get an ISO 3166 alpha-2 code; any other name is kept as given.
 */
public record Destination(String code) {

    public static final Destination USA = new Destination("US");
    public static final Destination BOLIVIA = new Destination("BO");
    public static final Destination INDIA = new Destination("IN");

    private static final Map<String, Destination> ALIASES = Map.ofEntries(
            Map.entry("US", USA), Map.entry("USA", USA), Map.entry("UNITED STATES", USA),
            Map.entry("UNITED STATES OF AMERICA", USA),
            Map.entry("BO", BOLIVIA), Map.entry("BOL", BOLIVIA), Map.entry("BOLIVIA", BOLIVIA),
            Map.entry("IN", INDIA), Map.entry("IND", INDIA), Map.entry("INDIA", INDIA));

    public static Destination of(String country) {
        if (country == null || country.isBlank()) {
            throw new IllegalArgumentException("country is required");
        }
        String key = country.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
        // Dots are ignored for matching, so "U.S.A." and "u.s." are the USA. An unmatched name keeps
        // its dots, so input made only of dots ("..") stays a non-empty "other" destination.
        String aliasKey = key.replace(".", "").trim();
        return ALIASES.getOrDefault(aliasKey, new Destination(key));
    }
}
