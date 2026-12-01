package com.stockflow.inventory;

import java.time.Instant;
import java.util.UUID;

public record StockMovementResponse(
        UUID id, UUID productId, MovementType type, int quantity,
        UUID supplierId, UUID orderId, Instant occurredAt) {
    static StockMovementResponse from(StockMovement movement) {
        return new StockMovementResponse(movement.getId(), movement.getProductId(), movement.getType(),
                movement.getQuantity(), movement.getSupplierId(), movement.getOrderId(),
                movement.getOccurredAt());
    }
}
