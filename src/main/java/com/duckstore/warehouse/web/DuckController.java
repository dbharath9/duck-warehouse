package com.duckstore.warehouse.web;

import com.duckstore.warehouse.application.AddDuckResult;
import com.duckstore.warehouse.application.DuckService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/ducks")
public class DuckController {

    private final DuckService service;

    public DuckController(DuckService service) {
        this.service = service;
    }

    /** 201 when a new duck is created, 200 with merged=true when stock was added to an existing one. */
    @PostMapping
    public ResponseEntity<AddDuckResponse> add(@Valid @RequestBody AddDuckRequest request) {
        AddDuckResult result = service.add(request.color(), request.size(), request.price(), request.quantity());
        AddDuckResponse body = new AddDuckResponse(DuckResponse.from(result.duck()), result.merged());
        if (result.merged()) {
            return ResponseEntity.ok(body);
        }
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(result.duck().id()).toUri();
        return ResponseEntity.created(location).body(body);
    }
}
