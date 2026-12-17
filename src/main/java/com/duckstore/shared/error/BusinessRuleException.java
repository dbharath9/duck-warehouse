package com.duckstore.shared.error;

import java.util.Map;

/** A well-formed request that business rules cannot fulfil (HTTP 422). */
public class BusinessRuleException extends RuntimeException {

    private final Map<String, Object> details;

    public BusinessRuleException(String message, Map<String, Object> details) {
        super(message);
        this.details = Map.copyOf(details);
    }

    public Map<String, Object> details() {
        return details;
    }
}
