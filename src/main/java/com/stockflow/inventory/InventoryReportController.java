package com.stockflow.inventory;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryReportController {

    private final InventoryService inventoryService;

    public InventoryReportController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/low-stock")
    public List<LowStockProductResponse> findLowStockProducts() {
        return inventoryService.findLowStockProducts();
    }
}
