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
@RequestMapping("/api/v1/suppliers")
@Tag(name = "Fornecedores", description = "Cadastro e manutenção de fornecedores.")
@SecurityRequirement(name = "bearerAuth")
public class SupplierController {

    private final PartnerService service;

    public SupplierController(PartnerService service) { this.service = service; }

    @PostMapping
    @Operation(summary = "Cadastrar fornecedor")
    public ResponseEntity<PartnerResponse> create(@Valid @RequestBody PartnerRequest request) {
        PartnerResponse response = service.create(PartnerType.SUPPLIER, request);
        return ResponseEntity.created(URI.create("/api/v1/suppliers/" + response.id())).body(response);
    }

    @GetMapping
    @Operation(summary = "Listar fornecedores")
    public List<PartnerResponse> findAll() { return service.findAll(PartnerType.SUPPLIER); }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar fornecedor")
    public PartnerResponse findById(@PathVariable UUID id) {
        return service.findById(PartnerType.SUPPLIER, id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualizar fornecedor")
    public PartnerResponse update(@PathVariable UUID id, @Valid @RequestBody PartnerRequest request) {
        return service.update(PartnerType.SUPPLIER, id, request);
    }

    @PatchMapping("/{id}/deactivate")
    @Operation(summary = "Desativar fornecedor")
    public ResponseEntity<Void> deactivate(@PathVariable UUID id) {
        service.deactivate(PartnerType.SUPPLIER, id);
        return ResponseEntity.noContent().build();
    }
}
