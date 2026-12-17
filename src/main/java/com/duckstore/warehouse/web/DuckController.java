package com.duckstore.warehouse.web;

import com.duckstore.warehouse.application.AddDuckResult;
import com.duckstore.warehouse.application.DuckService;
import com.duckstore.warehouse.domain.SortDirection;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/ducks")
public class DuckController {

    private final DuckService service;

    public DuckController(DuckService service) {
        this.service = service;
    }

    /** Active ducks sorted by quantity; {@code order} is asc (default) or desc. */
    @GetMapping
    public List<DuckResponse> list(@RequestParam(defaultValue = "asc") String order) {
        SortDirection direction = switch (order.toLowerCase()) {
            case "asc" -> SortDirection.ASC;
            case "desc" -> SortDirection.DESC;
            default -> throw new IllegalSortOrderException(order);
        };
        return service.list(direction).stream().map(DuckResponse::from).toList();
    }

    @GetMapping("/{id}")
    public DuckResponse get(@PathVariable int id) {
        return DuckResponse.from(service.get(id));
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

    @PatchMapping("/{id}")
    public DuckResponse update(@PathVariable int id, @Valid @RequestBody UpdateDuckRequest request) {
        return DuckResponse.from(service.update(id, request.price(), request.quantity(), request.version()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable int id) {
        service.delete(id);
    }
}
