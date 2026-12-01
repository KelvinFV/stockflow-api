package com.stockflow.inventory;

import jakarta.validation.Valid;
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
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    public InventoryBalanceResponse getBalance(@PathVariable UUID productId) {
        return inventoryService.getBalance(productId);
    }

    @GetMapping("/movements")
    public List<StockMovementResponse> getMovements(@PathVariable UUID productId) {
        return inventoryService.getMovements(productId);
    }

    @PostMapping("/entries")
    public InventoryBalanceResponse registerEntry(@PathVariable UUID productId,
            @Valid @RequestBody StockChangeRequest request) {
        return inventoryService.registerEntry(productId, request);
    }

    @PostMapping("/exits")
    public InventoryBalanceResponse registerExit(@PathVariable UUID productId,
            @Valid @RequestBody StockExitRequest request) {
        return inventoryService.registerExit(productId, request);
    }
}
