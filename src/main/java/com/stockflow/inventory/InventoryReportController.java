package com.stockflow.inventory;

import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/inventory")
@Tag(name = "Estoque", description = "Relatórios de disponibilidade e reposição de produtos.")
@SecurityRequirement(name = "bearerAuth")
public class InventoryReportController {

    private final InventoryService inventoryService;

    public InventoryReportController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/low-stock")
    @Operation(summary = "Listar produtos no limite mínimo ou abaixo")
    public List<LowStockProductResponse> findLowStockProducts() {
        return inventoryService.findLowStockProducts();
    }
}
