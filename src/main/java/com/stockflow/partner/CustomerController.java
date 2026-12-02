package com.stockflow.partner;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Clientes", description = "Cadastro e manutenção de clientes.")
@SecurityRequirement(name = "bearerAuth")
public class CustomerController {

    private final PartnerService service;

    public CustomerController(PartnerService service) { this.service = service; }

    @PostMapping
    @Operation(summary = "Cadastrar cliente")
    public ResponseEntity<PartnerResponse> create(@Valid @RequestBody PartnerRequest request) {
        PartnerResponse response = service.create(PartnerType.CUSTOMER, request);
        return ResponseEntity.created(URI.create("/api/v1/customers/" + response.id())).body(response);
    }

    @GetMapping
    @Operation(summary = "Listar clientes")
    public List<PartnerResponse> findAll() { return service.findAll(PartnerType.CUSTOMER); }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar cliente")
    public PartnerResponse findById(@PathVariable UUID id) {
        return service.findById(PartnerType.CUSTOMER, id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualizar cliente")
    public PartnerResponse update(@PathVariable UUID id, @Valid @RequestBody PartnerRequest request) {
        return service.update(PartnerType.CUSTOMER, id, request);
    }

    @PatchMapping("/{id}/deactivate")
    @Operation(summary = "Desativar cliente")
    public ResponseEntity<Void> deactivate(@PathVariable UUID id) {
        service.deactivate(PartnerType.CUSTOMER, id);
        return ResponseEntity.noContent().build();
    }
}
