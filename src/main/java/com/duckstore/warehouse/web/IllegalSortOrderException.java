package com.duckstore.warehouse.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class IllegalSortOrderException extends ResponseStatusException {
    IllegalSortOrderException(String order) {
        super(HttpStatus.BAD_REQUEST, "order must be 'asc' or 'desc', got '" + order + "'");
    }
}
