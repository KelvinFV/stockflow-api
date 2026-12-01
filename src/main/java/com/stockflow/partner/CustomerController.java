package com.stockflow.partner;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final PartnerService service;

    public CustomerController(PartnerService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<PartnerResponse> create(@Valid @RequestBody PartnerRequest request) {
        PartnerResponse response = service.create(PartnerType.CUSTOMER, request);
        return ResponseEntity.created(URI.create("/api/v1/customers/" + response.id())).body(response);
    }

    @GetMapping
    public List<PartnerResponse> findAll() { return service.findAll(PartnerType.CUSTOMER); }

    @GetMapping("/{id}")
    public PartnerResponse findById(@PathVariable UUID id) {
        return service.findById(PartnerType.CUSTOMER, id);
    }

    @PutMapping("/{id}")
    public PartnerResponse update(@PathVariable UUID id, @Valid @RequestBody PartnerRequest request) {
        return service.update(PartnerType.CUSTOMER, id, request);
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<Void> deactivate(@PathVariable UUID id) {
        service.deactivate(PartnerType.CUSTOMER, id);
        return ResponseEntity.noContent().build();
    }
}
