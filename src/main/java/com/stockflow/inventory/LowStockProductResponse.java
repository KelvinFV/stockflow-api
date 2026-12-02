package com.stockflow.inventory;

import java.util.UUID;

public record LowStockProductResponse(
        UUID productId,
        String sku,
        String name,
        String categoryName,
        int quantity,
        int minimumStock) {
}
