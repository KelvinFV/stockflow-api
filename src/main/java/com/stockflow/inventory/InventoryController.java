package com.stockflow.inventory;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/inventory/products/{productId}")
@Tag(name = "Estoque", description = "Consulta de saldo e registro de movimentações de estoque.")
@SecurityRequirement(name = "bearerAuth")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    @Operation(summary = "Consultar saldo do produto")
    public InventoryBalanceResponse getBalance(@PathVariable UUID productId) {
        return inventoryService.getBalance(productId);
    }

    @GetMapping("/movements")
    @Operation(summary = "Consultar movimentações do produto")
    public List<StockMovementResponse> getMovements(@PathVariable UUID productId) {
        return inventoryService.getMovements(productId);
    }

    @PostMapping("/entries")
    @Operation(summary = "Registrar entrada de estoque")
    public InventoryBalanceResponse registerEntry(@PathVariable UUID productId,
            @Valid @RequestBody StockChangeRequest request) {
        return inventoryService.registerEntry(productId, request);
    }

    @PostMapping("/exits")
    @Operation(summary = "Registrar saída de estoque")
    public InventoryBalanceResponse registerExit(@PathVariable UUID productId,
            @Valid @RequestBody StockExitRequest request) {
        return inventoryService.registerExit(productId, request);
    }
}
