package com.stockflow.inventory;

import java.time.Instant;
import java.util.UUID;

public record InventoryBalanceResponse(UUID productId, int quantity, Instant updatedAt) {
    static InventoryBalanceResponse from(InventoryBalance balance) {
        return new InventoryBalanceResponse(balance.getProductId(), balance.getQuantity(),
                balance.getUpdatedAt());
    }

    static InventoryBalanceResponse empty(UUID productId) {
        return new InventoryBalanceResponse(productId, 0, null);
    }
}
