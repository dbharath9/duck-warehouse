package com.duckstore.store.web;

import com.duckstore.store.application.QuoteService;
import com.duckstore.store.domain.order.Destination;
import com.duckstore.store.domain.order.Order;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The store's single endpoint: price an order. Nothing is reserved or stored. */
@RestController
@RequestMapping("/api/store")
public class QuoteController {

    private final QuoteService service;

    public QuoteController(QuoteService service) {
        this.service = service;
    }

    @PostMapping("/quotes")
    public QuoteResponse quote(@Valid @RequestBody QuoteRequest request) {
        Order order = new Order(request.color(), request.size(), request.quantity(),
                Destination.of(request.country()), request.shippingMode());
        return QuoteResponse.from(service.quote(order));
    }
}
